package com.livesklad.callerid

import android.app.Application
import com.livesklad.callerid.app.AppContainer

class CallerIdApplication : Application() {

    val container: AppContainer by lazy {
        AppContainer(this)
    }
}
