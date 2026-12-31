@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.kokomasoft.mongle.platform

import com.kokomasoft.mongle.port.data
import com.kokomasoft.mongle.port.toBytes
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSLog
import platform.Foundation.NSUserDefaults
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/** API 키와 로그인 토큰은 키체인에 둔다. 이 기기를 떠나지 않고 백업에도 담기지 않는다. */
object Vault {
    init {
        // 키체인은 앱을 지워도 남는다. 다시 깔았을 때 예전 키가 되살아나지 않게 비운다.
        val notes = NSUserDefaults.standardUserDefaults
        if (!notes.boolForKey("settled")) {
            query(null) { SecItemDelete(it) }
            notes.setBool(true, "settled")
        }
    }

    private fun <T> query(name: String?, work: (CFMutableDictionaryRef) -> T): T {
        val q = CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)!!
        CFDictionarySetValue(q, kSecClass, kSecClassGenericPassword)
        put(q, kSecAttrService, "com.kokomasoft.mongle")
        if (name != null) put(q, kSecAttrAccount, name)
        try { return work(q) } finally { CFRelease(q) }
    }

    private fun put(q: CFMutableDictionaryRef, key: CFTypeRef?, value: Any) {
        val v = CFBridgingRetain(value)
        CFDictionarySetValue(q, key, v)
        CFRelease(v)
    }

    fun read(name: String): String? = query(name) { q ->
        CFDictionarySetValue(q, kSecReturnData, kCFBooleanTrue)
        memScoped {
            val out = alloc<CFTypeRefVar>()
            if (SecItemCopyMatching(q, out.ptr) != errSecSuccess) null else (CFBridgingRelease(out.value) as? NSData)?.toBytes()?.decodeToString()
        }
    }

    fun write(name: String, value: String?) {
        query(name) { SecItemDelete(it) }
        if (value == null) return
        val done = query(name) { q ->
            put(q, kSecValueData, value.encodeToByteArray().data())
            CFDictionarySetValue(q, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
            SecItemAdd(q, null)
        }
        if (done != errSecSuccess) NSLog("키체인에 적지 못함")
    }
}
