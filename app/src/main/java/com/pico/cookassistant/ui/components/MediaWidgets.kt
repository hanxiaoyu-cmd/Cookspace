package com.pico.cookassistant.ui.components

import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.LruCache
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pico.cookassistant.data.remote.BilibiliGuideClient
import com.pico.cookassistant.data.remote.HttpJsonHelper
import com.pico.cookassistant.data.remote.LlmRecipeClient
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.model.BilibiliStreamInfo
import com.pico.cookassistant.domain.model.CookingStep
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.domain.model.RecipeSourceType
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.theme.DishThemeExtractor
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.KitchenRadii
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.ToggleableChip
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

private object SpatialImageBitmapCache {
    private const val MAX_EDGE_PX = 960
    private val cache = LruCache<String, ImageBitmap>(32)

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }

    fun decodeDownsampled(bytes: ByteArray, paletteCacheKey: String? = null): ImageBitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
        var sample = 1
        while (boundsOpts.outWidth / sample > MAX_EDGE_PX || boundsOpts.outHeight / sample > MAX_EDGE_PX) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
        if (!paletteCacheKey.isNullOrBlank()) {
            runCatching { DishThemeExtractor.extractAndCacheFromBitmap(paletteCacheKey, bmp) }
        }
        return bmp.asImageBitmap()
    }
}

/**
 * Loads `asset://...`, `http(s)://...`, or local file images with downsampled LRU caching
 * and automatic real-photo dish palette extraction for our dish-adaptive 3D glass UI.
 */
@Composable
fun NetworkOrLocalImage(
    urlOrPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    extractDishTheme: Boolean = true,
    offlineFallbackAssetPath: String? = null,
    fallback: @Composable () -> Unit = {},
) {
    if (urlOrPath.isBlank() && offlineFallbackAssetPath.isNullOrBlank()) {
        fallback()
        return
    }
    val context = LocalContext.current
    var bitmap by remember(urlOrPath, offlineFallbackAssetPath) {
        mutableStateOf(
            SpatialImageBitmapCache.get(urlOrPath)
                ?: offlineFallbackAssetPath?.let { SpatialImageBitmapCache.get(it) },
        )
    }

    LaunchedEffect(urlOrPath, offlineFallbackAssetPath) {
        if (bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            fun loadAsset(path: String): ImageBitmap? = runCatching {
                val assetPath = path.removePrefix("asset://")
                val bytes = context.assets.open(assetPath).use { it.readBytes() }
                if (bytes.isNotEmpty()) {
                    SpatialImageBitmapCache.decodeDownsampled(
                        bytes = bytes,
                        paletteCacheKey = if (extractDishTheme) path else null,
                    )
                } else {
                    null
                }
            }.getOrNull()

            val primary = runCatching {
                when {
                    urlOrPath.isBlank() -> null
                    urlOrPath.startsWith("asset://") -> loadAsset(urlOrPath)
                    urlOrPath.startsWith("http") -> {
                        val headers = if (urlOrPath.contains("hdslb.com") || urlOrPath.contains("bilibili.com")) {
                            BilibiliGuideClient.mediaHeaders()
                        } else {
                            emptyMap()
                        }
                        val bytes = HttpJsonHelper.getBytes(urlOrPath, headers = headers)
                        if (bytes.isNotEmpty()) {
                            SpatialImageBitmapCache.decodeDownsampled(
                                bytes = bytes,
                                paletteCacheKey = if (extractDishTheme) urlOrPath else null,
                            )
                        } else {
                            null
                        }
                    }
                    else -> {
                        val f = File(urlOrPath)
                        if (f.exists()) {
                            val bytes = f.readBytes()
                            if (bytes.isNotEmpty()) {
                                SpatialImageBitmapCache.decodeDownsampled(
                                    bytes = bytes,
                                    paletteCacheKey = if (extractDishTheme) urlOrPath else null,
                                )
                            } else {
                                null
                            }
                        } else {
                            null
                        }
                    }
                }
            }.getOrNull()

            primary ?: offlineFallbackAssetPath?.let { loadAsset(it) }
        }
        if (loaded != null) {
            val key = if (urlOrPath.isNotBlank()) urlOrPath else offlineFallbackAssetPath!!
            SpatialImageBitmapCache.put(key, loaded)
            bitmap = loaded
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
        )
    } else {
        fallback()
    }
}

private fun applyFitCenterTransform(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
) {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
    val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
    val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()
    val scaleX: Float
    val scaleY: Float
    if (videoAspect > viewAspect) {
        scaleX = 1f
        scaleY = viewAspect / videoAspect
    } else {
        scaleX = videoAspect / viewAspect
        scaleY = 1f
    }
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    textureView.post {
        textureView.setTransform(matrix)
    }
}

/**
 * Spatial glass MP4 Video Player (`TextureView` + `MediaPlayer`) with:
 * - Strict single-active-audio gating via [isPlaybackActive] (eliminates Main vs MR double audio!)
 * - True aspect-ratio preservation (`fitCenter` Matrix)
 * - Synced step seeking & A-B interval loop
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BilibiliVideoPlayer(
    recipe: Recipe,
    currentStep: CookingStep,
    state: CookingStateHolder,
    videoHeight: Dp = 276.dp,
    compactControls: Boolean = false,
    isPlaybackActive: Boolean = true,
    inMrDarkSurface: Boolean = false,
) {
    var streamInfo by remember(recipe.id) { mutableStateOf<BilibiliStreamInfo?>(null) }
    var streamError by remember(recipe.id) { mutableStateOf<String?>(null) }
    var retryCounter by remember(recipe.id) { mutableIntStateOf(0) }
    var forceRefreshToken by remember(recipe.id) { mutableIntStateOf(0) }
    var autoRetriedExpired by remember(recipe.id) { mutableStateOf(false) }

    var mediaPlayerRef by remember(recipe.id) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(recipe.id) { mutableStateOf(false) }
    var isPlaying by remember(recipe.id) { mutableStateOf(false) }
    var isPortraitVideo by remember(recipe.id) { mutableStateOf(false) }
    var currentPosSec by remember(recipe.id) { mutableIntStateOf(0) }
    var totalDurSec by remember(recipe.id) { mutableIntStateOf(recipe.totalDurationSeconds.coerceAtLeast(60)) }

    val latestPlaybackActive by rememberUpdatedState(isPlaybackActive)
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val primaryText = if (inMrDarkSurface) KitchenColors.MrTextPrimary else PicoTheme.colorScheme.labelPrimary
    val secondaryText = if (inMrDarkSurface) KitchenColors.MrTextSecondary else PicoTheme.colorScheme.labelSecondary
    val accentText = if (inMrDarkSurface) dishPalette.accent else dishPalette.adaptiveTextColor()
    val offlineFallback = remember(recipe.title) { LlmRecipeClient.fallbackBundledDishCover(recipe.title) }

    val stepStartSec = currentStep.videoTimestampSeconds ?: 0
    val stepEndSec = currentStep.videoEndTimestampSeconds
        ?: recipe.steps.getOrNull(currentStep.index + 1)?.videoTimestampSeconds
        ?: totalDurSec

    LaunchedEffect(recipe.id, retryCounter, forceRefreshToken) {
        streamError = null
        isPrepared = false
        val force = (retryCounter > 0 || forceRefreshToken > 0)
        val result = state.resolveVideoStreamForRecipe(recipe, forceRefresh = force)
        result.onSuccess { streamInfo = it }
            .onFailure { streamError = it.message ?: "视频流解析失败" }
    }

    // Immediately pause whenever this container yields audio ownership, and sync latest saved timestamp on resume!
    LaunchedEffect(isPlaybackActive, isPrepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        if (!isPlaybackActive) {
            runCatching {
                val curSec = (mp.currentPosition / 1000).coerceAtLeast(0)
                state.recordVideoPlaybackPosition(recipe.id, curSec)
                if (mp.isPlaying) {
                    mp.pause()
                    isPlaying = false
                }
            }
        } else {
            runCatching {
                val savedSec = state.savedVideoPlaybackPosition(recipe.id)
                if (savedSec > 0 && kotlin.math.abs((mp.currentPosition / 1000) - savedSec) >= 2) {
                    mp.seekTo(savedSec * 1000)
                    currentPosSec = savedSec
                }
            }
        }
    }

    // Apply playback speed (0.75x slow-mo / 1.0x / 1.25x / 1.5x) without accidentally auto-resuming if paused
    LaunchedEffect(state.videoPlaybackSpeed, isPrepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            val wasPlaying = mp.isPlaying
            val params = mp.playbackParams
            params.speed = state.videoPlaybackSpeed
            mp.playbackParams = params
            if (!wasPlaying && mp.isPlaying) {
                mp.pause()
                isPlaying = false
            }
        }
    }

    LaunchedEffect(state.videoSeekRequestToken, isPrepared, isPlaybackActive) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (isPrepared && isPlaybackActive && state.videoSeekRequestToken > 0) {
            runCatching {
                mp.seekTo(state.videoTargetSeekSeconds * 1000)
                if (!mp.isPlaying && !state.isVideoPausedRequested) {
                    mp.start()
                    isPlaying = true
                }
            }
        }
    }

    LaunchedEffect(state.isVideoPausedRequested) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (state.isVideoPausedRequested && isPrepared && mp.isPlaying) {
            runCatching {
                mp.pause()
                isPlaying = false
                state.isVideoCurrentlyPlaying = false
            }
        }
    }

    LaunchedEffect(state.videoTogglePlayPauseToken, isPrepared, isPlaybackActive) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (state.videoTogglePlayPauseToken > 0 && isPrepared && isPlaybackActive) {
            runCatching {
                if (mp.isPlaying) {
                    mp.pause()
                    isPlaying = false
                } else {
                    mp.start()
                    isPlaying = true
                }
                state.isVideoCurrentlyPlaying = isPlaying
            }
        }
    }

    LaunchedEffect(isPrepared, state.isStepAbLoopEnabled, stepStartSec, stepEndSec, isPlaybackActive) {
        while (isActive) {
            val mp = mediaPlayerRef
            if (mp != null && isPrepared) {
                runCatching {
                    if (!isPlaybackActive && mp.isPlaying) {
                        mp.pause()
                    }
                    val posMs = mp.currentPosition
                    currentPosSec = (posMs / 1000).coerceAtLeast(0)
                    isPlaying = mp.isPlaying
                    if (isPlaybackActive) {
                        state.isVideoCurrentlyPlaying = isPlaying
                        state.recordVideoPlaybackPosition(recipe.id, currentPosSec)
                    }
                    if (isPlaybackActive && state.isStepAbLoopEnabled && mp.isPlaying && stepEndSec > stepStartSec + 3) {
                        if (posMs >= stepEndSec * 1000) {
                            mp.seekTo(stepStartSec * 1000)
                        }
                    }
                }
            }
            delay(250L)
        }
    }

    DisposableEffect(recipe.id) {
        onDispose {
            runCatching {
                mediaPlayerRef?.stop()
                mediaPlayerRef?.release()
            }
            mediaPlayerRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (inMrDarkSurface) {
                    Modifier
                } else {
                    Modifier
                        .liquidGlassSurface(
                            cornerRadius = KitchenRadii.Card,
                            tone = GlassSurfaceTone.STANDARD,
                            customAccent = dishPalette.accent,
                        )
                        .padding(14.dp)
                },
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val boxAspect = if (isPortraitVideo) 4f / 3f else 16f / 9f
        val maxBoxHeight = if (isPortraitVideo) videoHeight + 36.dp else videoHeight
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(boxAspect)
                .heightIn(max = maxBoxHeight)
                .clip(RoundedCornerShape(KitchenRadii.Inner))
                .background(Color(0xD9070B12)),
            contentAlignment = Alignment.Center,
        ) {
            if (!isPrepared && recipe.coverUrlOrPath.isNotBlank()) {
                NetworkOrLocalImage(
                    urlOrPath = recipe.coverUrlOrPath,
                    contentDescription = recipe.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    offlineFallbackAssetPath = offlineFallback,
                )
            }

            val activeStream = streamInfo
            if (activeStream != null && streamError == null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            isOpaque = false
                            val tv = this
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                private var boundSurface: Surface? = null
                                private var curViewW = 0
                                private var curViewH = 0
                                private var curVideoW = 0
                                private var curVideoH = 0

                                override fun onSurfaceTextureAvailable(
                                    surfaceTexture: SurfaceTexture,
                                    width: Int,
                                    height: Int,
                                ) {
                                    curViewW = width
                                    curViewH = height
                                    val surface = Surface(surfaceTexture)
                                    boundSurface = surface
                                    val player = MediaPlayer()
                                    mediaPlayerRef = player
                                    runCatching {
                                        player.setAudioAttributes(
                                            AudioAttributes.Builder()
                                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                                .build(),
                                        )
                                        player.setSurface(surface)
                                        player.setDataSource(ctx, Uri.parse(activeStream.mp4Url), activeStream.headers)
                                        player.setOnVideoSizeChangedListener { _, vw, vh ->
                                            if (vw > 0 && vh > 0) {
                                                curVideoW = vw
                                                curVideoH = vh
                                                isPortraitVideo = vh > vw
                                                applyFitCenterTransform(tv, curViewW, curViewH, vw, vh)
                                            }
                                        }
                                        player.setOnPreparedListener { mp ->
                                            isPrepared = true
                                            totalDurSec = (mp.duration / 1000).coerceAtLeast(1)
                                            if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                                                curVideoW = mp.videoWidth
                                                curVideoH = mp.videoHeight
                                                isPortraitVideo = curVideoH > curVideoW
                                                applyFitCenterTransform(tv, curViewW, curViewH, curVideoW, curVideoH)
                                            }
                                            val savedResumeSec = state.savedVideoPlaybackPosition(recipe.id)
                                            val initialSeekSec = if (savedResumeSec > 0 && savedResumeSec < totalDurSec - 2) {
                                                savedResumeSec
                                            } else {
                                                stepStartSec
                                            }
                                            if (initialSeekSec > 0) {
                                                mp.seekTo(initialSeekSec * 1000)
                                                currentPosSec = initialSeekSec
                                            }
                                            if (state.videoPlaybackSpeed != 1.0f) {
                                                runCatching {
                                                    val params = mp.playbackParams
                                                    params.speed = state.videoPlaybackSpeed
                                                    mp.playbackParams = params
                                                }
                                            }
                                            if (latestPlaybackActive && !state.isVideoPausedRequested) {
                                                mp.start()
                                                isPlaying = true
                                            } else {
                                                if (mp.isPlaying) mp.pause()
                                                isPlaying = false
                                            }
                                        }
                                        player.setOnErrorListener { _, what, extra ->
                                            if (!autoRetriedExpired) {
                                                autoRetriedExpired = true
                                                forceRefreshToken++
                                            } else {
                                                streamError = "播放器解码异常 ($what/$extra)"
                                            }
                                            true
                                        }
                                        player.prepareAsync()
                                    }.onFailure { err ->
                                        streamError = "视频流加载失败：${err.message}"
                                    }
                                }

                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                                    curViewW = w
                                    curViewH = h
                                    applyFitCenterTransform(tv, w, h, curVideoW, curVideoH)
                                }

                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                    runCatching {
                                        mediaPlayerRef?.release()
                                        mediaPlayerRef = null
                                        boundSurface?.release()
                                        boundSurface = null
                                    }
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                            }
                        }
                    },
                )
            }

            if (streamError != null) {
                Column(
                    modifier = Modifier
                        .liquidGlassSurface(
                            elevationZ = 8f,
                            cornerRadius = 16.dp,
                            tone = GlassSurfaceTone.ELEVATED,
                        )
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(streamError ?: "视频暂时不可用", color = KitchenColors.RoseAlert)
                    Button(
                        onClick = { retryCounter++ },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) {
                        Text("重新加载", fontWeight = FontWeight.SemiBold)
                    }
                }
            } else if (!isPrepared) {
                Box(
                    modifier = Modifier
                        .background(Color(0x990D121D), RoundedCornerShape(999.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text("正在缓冲教学视频…", style = PicoTheme.typography.bodySmall)
                }
            }
        }

        // Interactive scrubbable timeline Slider + live clock readout
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = TimeFormat.formatClock(currentPosSec),
                    style = PicoTheme.typography.bodyTiny,
                    color = accentText,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = TimeFormat.formatClock(totalDurSec),
                    style = PicoTheme.typography.bodyTiny,
                    color = secondaryText,
                )
            }
            Slider(
                value = currentPosSec.coerceIn(0, totalDurSec.coerceAtLeast(1)).toFloat(),
                onValueChange = { raw ->
                    val target = raw.roundToInt().coerceIn(0, totalDurSec.coerceAtLeast(1))
                    currentPosSec = target
                    state.recordVideoPlaybackPosition(recipe.id, target)
                    val mp = mediaPlayerRef
                    if (mp != null && isPrepared) {
                        runCatching { mp.seekTo(target * 1000) }
                    }
                },
                valueRange = 0f..totalDurSec.coerceAtLeast(1).toFloat(),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val mp = mediaPlayerRef
                    if (mp != null && isPrepared) {
                        if (mp.isPlaying) {
                            mp.pause()
                            isPlaying = false
                        } else if (isPlaybackActive) {
                            state.isVideoPausedRequested = false
                            mp.start()
                            isPlaying = true
                        }
                    }
                },
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.PearlPrimary,
                    contentColor = KitchenColors.InkDark,
                ),
                leadingIcon = {
                    Icon(
                        painter = if (isPlaying) KitchenIcons.PauseBars else KitchenIcons.PlayTriangle,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                },
            ) {
                Text(if (isPlaying) "暂停" else "播放", fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = { state.seekVideoToSeconds(stepStartSec) },
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.GlassControlFill,
                    contentColor = primaryText,
                ),
                leadingIcon = {
                    Icon(
                        painter = KitchenIcons.ResetCenter,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                    )
                },
            ) {
                Text(TimeFormat.formatClock(stepStartSec))
            }

            // Playback speed toggle (0.75x slow-mo for knife/stir-fry skills, 1.0x, 1.25x, 1.5x)
            val isSlowMo = state.videoPlaybackSpeed < 0.95f
            val speedLabel = when {
                state.videoPlaybackSpeed < 0.90f -> "0.75×"
                state.videoPlaybackSpeed < 1.15f -> "1.0×"
                state.videoPlaybackSpeed < 1.40f -> "1.25×"
                else -> "1.5×"
            }
            Button(
                onClick = { state.cycleVideoPlaybackSpeed() },
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSlowMo) dishPalette.pillBg else KitchenColors.GlassControlSubtle,
                    contentColor = if (isSlowMo) accentText else primaryText,
                ),
                leadingIcon = {
                    Icon(
                        painter = KitchenIcons.SpeedGauge,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                },
            ) {
                Text(speedLabel, fontWeight = if (isSlowMo) FontWeight.SemiBold else FontWeight.Normal)
            }

            if (!compactControls) {
                Button(
                    onClick = { state.seekVideoToSeconds((currentPosSec - 10).coerceAtLeast(0)) },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlSubtle,
                        contentColor = primaryText,
                    ),
                ) { Text("-10s") }

                Button(
                    onClick = { state.seekVideoToSeconds((currentPosSec + 10).coerceAtMost(totalDurSec)) },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlSubtle,
                        contentColor = primaryText,
                    ),
                ) { Text("+10s") }
            }

            ToggleableChip(
                label = {
                    Text(if (state.isStepAbLoopEnabled) "单步循环中" else "单步循环")
                },
                isToggleOn = state.isStepAbLoopEnabled,
                onClick = { state.isStepAbLoopEnabled = !state.isStepAbLoopEnabled },
            )
        }
    }
}

@Composable
fun StepVisualCard(
    recipe: Recipe,
    step: CookingStep,
    state: CookingStateHolder,
    videoHeight: Dp = 276.dp,
    compactControls: Boolean = false,
    isPlaybackActive: Boolean = true,
    inMrDarkSurface: Boolean = false,
) {
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val offlineFallback = remember(recipe.title) { LlmRecipeClient.fallbackBundledDishCover(recipe.title) }
    val showCoverAtFinalStep = step.index >= recipe.steps.lastIndex && recipe.coverUrlOrPath.isNotBlank()
    when {
        !recipe.bvid.isNullOrBlank() -> {
            BilibiliVideoPlayer(
                recipe = recipe,
                currentStep = step,
                state = state,
                videoHeight = videoHeight,
                compactControls = compactControls,
                isPlaybackActive = isPlaybackActive,
                inMrDarkSurface = inMrDarkSurface,
            )
        }

        !step.imageUrlOrPath.isNullOrBlank() || showCoverAtFinalStep -> {
            val imgSource = step.imageUrlOrPath ?: recipe.coverUrlOrPath
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .heightIn(max = videoHeight)
                    .then(
                        if (inMrDarkSurface) {
                            Modifier.clip(RoundedCornerShape(KitchenRadii.Inner))
                        } else {
                            Modifier.liquidGlassSurface(
                                cornerRadius = KitchenRadii.Card,
                                tone = GlassSurfaceTone.STANDARD,
                                customAccent = dishPalette.accent,
                            )
                        },
                    ),
            ) {
                NetworkOrLocalImage(
                    urlOrPath = imgSource,
                    contentDescription = step.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    offlineFallbackAssetPath = offlineFallback,
                    fallback = { ActionTagVisualBanner(step, videoHeight, dishPalette.accent, inMrDarkSurface) },
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.55f to Color.Transparent,
                                1f to Color(0xCC090D14),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${step.actionVisualTag.title} · ${step.heatLevel}",
                        style = PicoTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = TimeFormat.formatHumanDuration(step.durationSeconds),
                        style = PicoTheme.typography.bodySmall,
                        color = dishPalette.accent,
                    )
                }
            }
        }

        else -> {
            ActionTagVisualBanner(
                step = step,
                height = videoHeight,
                dishAccent = dishPalette.accent,
                inMrDarkSurface = inMrDarkSurface,
            )
        }
    }
}

@Composable
fun ActionTagVisualBanner(
    step: CookingStep,
    height: Dp,
    dishAccent: Color? = null,
    inMrDarkSurface: Boolean = false,
) {
    val (tagAccent, tagAura) = KitchenColors.visualTagPalette(step.actionVisualTag)
    val accent = dishAccent ?: tagAccent
    val softAura = dishAccent?.copy(alpha = 0.14f) ?: tagAura
    val primaryText = if (inMrDarkSurface) KitchenColors.MrTextPrimary else PicoTheme.colorScheme.labelPrimary
    val secondaryText = if (inMrDarkSurface) KitchenColors.MrTextSecondary else PicoTheme.colorScheme.labelSecondary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .then(
                if (inMrDarkSurface) {
                    Modifier
                        .clip(RoundedCornerShape(KitchenRadii.Inner))
                        .background(Color(0x99101520))
                } else {
                    Modifier.liquidGlassSurface(
                        cornerRadius = KitchenRadii.Card,
                        tone = GlassSurfaceTone.STANDARD,
                        customAccent = accent,
                    )
                },
            )
            .drawBehind {
                val haloCenter = Offset(size.width * 0.80f, size.height * 0.28f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(softAura, Color.Transparent),
                        center = haloCenter,
                        radius = size.maxDimension * 0.65f,
                    ),
                )
            }
            .padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .background(accent.copy(alpha = 0.18f), RoundedCornerShape(KitchenRadii.Pill))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "${step.actionVisualTag.badgeCode} · ${step.heatLevel}",
                    color = accent,
                    style = PicoTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "建议时长 ${TimeFormat.formatHumanDuration(step.durationSeconds)}",
                style = PicoTheme.typography.bodySmall,
                color = secondaryText,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = step.actionVisualTag.title,
                style = PicoTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = primaryText,
            )
            Text(
                text = step.actionVisualTag.subtitle,
                style = PicoTheme.typography.bodyMedium,
                color = secondaryText,
            )
        }
    }
}
