package com.kokomasoft.mongle.platform

import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.kokomasoft.mongle.R
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.Words

/** 어느 언어로 말할지 정한다. 안드로이드 13부터는 시스템의 앱별 언어 설정이 기억하고, 그 전에는 앱이 기억한다. */
object Tongue {
    private fun notes(context: Context) = context.getSharedPreferences("tongue", Context.MODE_PRIVATE)

    fun picked(context: Context): Lang? {
        val tag = if (Build.VERSION.SDK_INT >= 33) context.getSystemService(LocaleManager::class.java).applicationLocales.takeIf { !it.isEmpty }?.get(0)?.toLanguageTag()
        else notes(context).getString("lang", null)
        return tag?.let { Lang.of(listOf(it)) }
    }

    /** 화면을 직접 다시 그려야 하면 true. 안드로이드 13부터는 시스템이 다시 그린다. */
    fun pick(context: Context, lang: Lang?): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales = if (lang == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(lang.tag)
            return false
        }
        notes(context).edit().putString("lang", lang?.tag).apply()
        settle(context, lang)
        return true
    }

    fun settle(context: Context, picked: Lang? = picked(context)) {
        val phone = Resources.getSystem().configuration.locales
        val lang = picked ?: Lang.of(List(phone.size()) { phone[it].toLanguageTag() })
        if (lang == Words.lang) return
        Words.lang = lang
        // 위젯에 적힌 말도 새 언어로 바꾼다.
        val app = context.applicationContext
        Thread { PetWidget.refresh(app, PetStore(app).load()) }.start()
    }
}

/** 언어마다 그 글자가 다 들어 있는 둥근 글꼴. 없는 글자는 시스템 글꼴로 그려진다. */
fun fontFile(lang: Lang): Int = when (lang) {
    Lang.KO -> R.font.jua
    Lang.JA -> R.font.rounded_ja
    Lang.ZH_CN -> R.font.kuaile
    Lang.ZH_TW -> R.font.huninn
    Lang.RU -> R.font.nunito
    Lang.TH -> R.font.mali
    else -> R.font.baloo
}

class MongleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Tongue.settle(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Tongue.settle(this)
    }
}
