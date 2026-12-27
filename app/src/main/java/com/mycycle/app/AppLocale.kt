package com.mycycle.app

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale

/**
 * 앱 전역에서 현재 언어(로케일)의 리소스 문자열을 읽는 도우미.
 *
 * - UI 레이어는 Activity/Context 의 getString 을 그대로 써도 되지만,
 *   CycleCalculator·PillCalculator·BackupCodec·날짜 표기처럼 Context 없이 동작하는
 *   순수 로직도 같은 언어 문자열을 내야 하므로, Application/Activity 가 자기 Resources 를
 *   여기에 연결(attach)해 두고 로직은 AppLocale.get(...) 으로 읽는다.
 * - 기본 values/ 는 영어, 한국어는 values-ko/ 에 있다. 10개 언어 외의 기기 언어는
 *   영어 resources 로 폴백되므로, 날짜 포맷 로케일도 지원 언어가 아니면 Locale.US(영어)로 맞춘다.
 */
object AppLocale {
    @Volatile
    private var res: Resources? = null

    fun attach(resources: Resources) {
        res = resources
    }

    fun resources(): Resources? = res

    fun get(@StringRes id: Int, vararg args: Any): String {
        val r = res ?: return ""
        return if (args.isEmpty()) r.getString(id) else r.getString(id, *args)
    }

    fun quantity(@PluralsRes id: Int, quantity: Int, vararg args: Any): String {
        val r = res ?: return ""
        return r.getQuantityString(id, quantity, *args)
    }

    /** 날짜·요일 포맷에 쓸 로케일. resources 가 고른 언어와 같은 언어로 맞춘다. */
    fun locale(): Locale {
        val tag = res?.configuration?.locales?.get(0) ?: return Locale.US
        return supportedLocale(tag)
    }

    private fun supportedLocale(tag: Locale): Locale {
        val lang = tag.language
        return when (lang) {
            "ko" -> Locale.KOREAN
            "ja" -> Locale.JAPANESE
            "zh" -> {
                val traditional = tag.country.equals("TW", ignoreCase = true) ||
                    tag.country.equals("HK", ignoreCase = true) ||
                    tag.country.equals("MO", ignoreCase = true) ||
                    tag.script.equals("Hant", ignoreCase = true)
                // values-zh-rTW(번체)만 제공하므로 번체가 아니면 기본 영어로 폴백
                if (traditional) Locale.TRADITIONAL_CHINESE else Locale.US
            }
            "es" -> Locale.forLanguageTag("es-ES")
            "pt" -> Locale.forLanguageTag("pt-BR")
            "de" -> Locale.GERMAN
            "fr" -> Locale.FRENCH
            "in", "id" -> Locale.forLanguageTag("id-ID")
            "vi" -> Locale.forLanguageTag("vi-VN")
            else -> Locale.US
        }
    }
}
