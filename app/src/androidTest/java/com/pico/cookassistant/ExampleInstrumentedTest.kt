package com.pico.cookassistant

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pico.cookassistant.platform.LaunchActivity
import com.pico.cookassistant.ui.CookingSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun verifyPackageLivenessAndSessionInitialization() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val appContext = instrumentation.targetContext
        assertEquals("com.pico.cookassistant", appContext.packageName)

        val launchIntent = Intent(appContext, LaunchActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        assertNotNull(launchIntent.resolveActivity(appContext.packageManager))

        val session = CookingSession.getOrCreate(appContext)
        assertTrue(session.allRecipes.size >= 4)
    }
}
