package com.jairo.calendariotrabajo

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*

/**
 * Instrumented test, which will execute on an Android device.
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun useAppContext() {
        // Context of the app under test.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        // El packageName en tiempo de ejecución es el applicationId (build.gradle.kts),
        // no el namespace, que sigue siendo com.jairo.calendariotrabajo.
        assertEquals("com.jairo.mishoras", appContext.packageName)
    }
}