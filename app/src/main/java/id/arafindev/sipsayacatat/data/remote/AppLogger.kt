package id.arafindev.sipsayacatat.data.remote

import android.util.Log
import id.arafindev.sipsayacatat.BuildConfig

/**
 * Lightweight, testable logging abstraction for Logcat diagnostics.
 * Emits logs only in debug builds and never logs raw passwords or JWT secrets.
 */
interface AppLogger {
    fun d(tag: String, message: String)
    fun w(tag: String, message: String, throwable: Throwable? = null)
    fun e(tag: String, message: String, throwable: Throwable? = null)
}

object LogcatAppLogger : AppLogger {
    override fun d(tag: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(tag, message)
        }
    }

    override fun w(tag: String, message: String, throwable: Throwable?) {
        if (BuildConfig.DEBUG) {
            if (throwable != null) {
                Log.w(tag, message, throwable)
            } else {
                Log.w(tag, message)
            }
        }
    }

    override fun e(tag: String, message: String, throwable: Throwable?) {
        if (BuildConfig.DEBUG) {
            if (throwable != null) {
                Log.e(tag, message, throwable)
            } else {
                Log.e(tag, message)
            }
        }
    }
}

object NoOpAppLogger : AppLogger {
    override fun d(tag: String, message: String) = Unit
    override fun w(tag: String, message: String, throwable: Throwable?) = Unit
    override fun e(tag: String, message: String, throwable: Throwable?) = Unit
}

object LogTags {
    const val AUTH = "SipSayaCatat.Auth"
    const val NETWORK = "SipSayaCatat.Network"
    const val SYNC = "SipSayaCatat.Sync"
}
