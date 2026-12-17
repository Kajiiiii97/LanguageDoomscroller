package com.langscroll.app

import android.app.Application
import com.langscroll.app.data.Prefs
import com.langscroll.app.net.YtDownloader
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class LangScrollApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        NewPipe.init(YtDownloader.instance, Localization("en", "US"), ContentCountry("US"))
    }
}
