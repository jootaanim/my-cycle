package com.mycycle.app

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.os.Process
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * 최후 안전망: 처리되지 않은 예외가 나면 스택 트레이스를 기기에 남겨 두고,
 * 다음 실행 때 복사할 수 있는 다이얼로그로 보여 준다.
 * (기기의 기본 크래시 처리·신고는 그대로 유지한다.)
 */
object CrashLog {
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_CHARS = 20000

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                save(appContext, error)
            } catch (_: Throwable) {
                // 기록 실패가 원래 예외 처리를 막지 않게 한다.
            }
            if (previous != null) previous.uncaughtException(thread, error)
            else Process.killProcess(Process.myPid())
        }
    }

    private fun save(context: Context, error: Throwable) {
        val sw = StringWriter()
        error.printStackTrace(PrintWriter(sw))
        val text = "time=" + System.currentTimeMillis() + "\n" + sw.toString()
        File(context.filesDir, FILE_NAME).writeText(text.take(MAX_CHARS))
    }

    /** 기록이 있으면 읽고 지운다(한 번만 보여 준다). */
    fun take(context: Context): String? {
        return try {
            val f = File(context.filesDir, FILE_NAME)
            if (!f.isFile) return null
            val text = f.readText()
            f.delete()
            text.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }
}

class MyCycleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLocale.attach(resources)
        CrashLog.install(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // 앱별 언어·기기 언어가 바뀌면 새 리소스로 다시 연결한다.
        AppLocale.attach(resources)
    }
}
