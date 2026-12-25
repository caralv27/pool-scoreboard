package com.example.apptemplate

import android.app.Application

class TemplateApplication : Application() {
    override fun onCreate() { super.onCreate(); initAndroid(this) }
}
