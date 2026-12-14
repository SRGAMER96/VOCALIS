package com.example

import android.app.Application
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp

private const val CRASH_PREFS = "vocalis_crash_log"
private const val KEY_LAST_CRASH = "last_crash_trace"

class VocalisApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        installCrashRecorder(this)
        runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        }.onFailure {
            Log.e("VocalisApplication", "FirebaseApp init failed", it)
        }
    }

    companion object {
        fun getRecordedCrash(context: Context): String? {
            return context.applicationContext
                .getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LAST_CRASH, null)
                ?.takeIf { it.isNotBlank() }
        }

        fun clearRecordedCrash(context: Context) {
            context.applicationContext
                .getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_CRASH)
                .apply()
        }

        private fun installCrashRecorder(context: Context) {
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            val appContext = context.applicationContext
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val stack = Log.getStackTraceString(throwable).take(3500)
                    val summary = "Thread: ${thread.name}\n${throwable.javaClass.simpleName}: ${throwable.message}\n\n$stack"
                    appContext.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_LAST_CRASH, summary)
                        .commit()
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }
}
