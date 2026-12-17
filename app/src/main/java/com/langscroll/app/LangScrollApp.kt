package com.langscroll.app

import android.app.Application
import com.langscroll.app.data.Prefs

class LangScrollApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }
}
