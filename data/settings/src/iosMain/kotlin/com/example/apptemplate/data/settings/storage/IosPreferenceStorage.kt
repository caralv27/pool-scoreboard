package com.example.apptemplate.data.settings.storage

import platform.Foundation.NSUserDefaults

class IosPreferenceStorage : PreferenceStorage {
    override fun read(key: String): String? = NSUserDefaults.standardUserDefaults.stringForKey(key)
    override fun write(key: String, value: String) { NSUserDefaults.standardUserDefaults.setObject(value, forKey = key) }
}
