package io.github.herotux.shwen

import android.app.Application
import android.os.Process
import java.lang.Thread
import kotlin.system.exitProcess

/**
 * Installs a last-chance handler for uncaught Kotlin/Java crashes.
 * The handler writes a small diagnostic report before Android terminates the process.
 */
class ShwenApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        val systemHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            // Keep this path deliberately small: it must still work when the app is unstable.
            try {
                CrashLogWriter.write(this, thread, throwable)
            } catch (_: Throwable) {
                // Never let a logging failure replace the original crash.
            }

            if (systemHandler != null) {
                systemHandler.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }
}
