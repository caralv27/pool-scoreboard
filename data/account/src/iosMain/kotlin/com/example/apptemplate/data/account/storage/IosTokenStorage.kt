@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.example.apptemplate.data.account.storage

import kotlinx.cinterop.*
import platform.CoreFoundation.*
import platform.Foundation.NSBundle
import platform.Security.*

class IosTokenStorage(private val serviceName: String = NSBundle.mainBundle.bundleIdentifier ?: "com.example.apptemplate") : TokenStorage {
    private fun <T> query(block: (CFMutableDictionaryRef) -> T): T {
        val service = CFStringCreateWithCString(null, serviceName, kCFStringEncodingUTF8)!!
        val account = CFStringCreateWithCString(null, "auth-token", kCFStringEncodingUTF8)!!
        val query = CFDictionaryCreateMutable(null, 0, null, null)!!
        try {
            CFDictionarySetValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionarySetValue(query, kSecAttrService, service)
            CFDictionarySetValue(query, kSecAttrAccount, account)
            return block(query)
        } finally {
            CFRelease(query); CFRelease(service); CFRelease(account)
        }
    }

    override suspend fun read(): String? = query { query ->
        CFDictionarySetValue(query, kSecReturnData, kCFBooleanTrue)
        CFDictionarySetValue(query, kSecMatchLimit, kSecMatchLimitOne)
        memScoped {
            val result = alloc<CFTypeRefVar>()
            val status = SecItemCopyMatching(query, result.ptr)
            if (status == errSecItemNotFound) return@memScoped null
            check(status == errSecSuccess) { "Unable to read secure session storage (OSStatus $status)." }
            val data: CFDataRef = result.value!!.reinterpret()
            try { CFDataGetBytePtr(data)!!.readBytes(CFDataGetLength(data).toInt()).decodeToString() }
            finally { CFRelease(data) }
        }
    }

    override suspend fun write(token: String) = query { query ->
        val bytes = token.encodeToByteArray()
        val data = bytes.usePinned { CFDataCreate(null, it.addressOf(0).reinterpret(), bytes.size.toLong()) }!!
        val attributes = CFDictionaryCreateMutable(null, 0, null, null)!!
        try {
            CFDictionarySetValue(attributes, kSecValueData, data)
            CFDictionarySetValue(attributes, kSecAttrAccessible, kSecAttrAccessibleWhenUnlockedThisDeviceOnly)
            var status = SecItemUpdate(query, attributes)
            if (status == errSecItemNotFound) {
                CFDictionarySetValue(query, kSecValueData, data)
                CFDictionarySetValue(query, kSecAttrAccessible, kSecAttrAccessibleWhenUnlockedThisDeviceOnly)
                status = SecItemAdd(query, null)
            }
            check(status == errSecSuccess) { "Unable to save secure session storage (OSStatus $status)." }
        } finally { CFRelease(attributes); CFRelease(data) }
    }

    override suspend fun clear() = query { query ->
        val status = SecItemDelete(query)
        check(status == errSecSuccess || status == errSecItemNotFound) { "Unable to clear secure session storage (OSStatus $status)." }
    }
}

