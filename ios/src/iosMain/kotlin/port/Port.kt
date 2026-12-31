@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.kokomasoft.mongle.port

import com.kokomasoft.mongle.core.Day
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.CoreCrypto.CC_SHA256
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.NSBundle
import platform.Foundation.NSCondition
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSError
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSLocale
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSString
import platform.Foundation.NSTimeZone
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLResponse
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDataDelegateProtocol
import platform.Foundation.NSURLSessionDataTask
import platform.Foundation.NSURLSessionResponseAllow
import platform.Foundation.NSURLSessionResponseDisposition
import platform.Foundation.NSURLSessionTask
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.localTimeZone
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.timeZoneForSecondsFromGMT
import platform.Security.SecKeyCreateWithData
import platform.Security.SecKeyVerifySignature
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecAttrKeyClass
import platform.Security.kSecAttrKeyClassPublic
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeRSA
import platform.Security.kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256
import platform.Security.kSecRandomDefault
import platform.darwin.NSObject
import platform.posix.AF_INET
import platform.posix.POLLIN
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_NOSIGPIPE
import platform.posix.SO_RCVTIMEO
import platform.posix.accept
import platform.posix.bind
import platform.posix.getsockname
import platform.posix.listen
import platform.posix.memcpy
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import platform.posix.timeval

/*
 * app/src/main/java/com/kokomasoft/mongle/port/Port.kt의 iOS 짝. 이름과 약속이 같아야 한다.
 */

const val YARD = true

val Io: CoroutineDispatcher = Dispatchers.IO

fun nowMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()

fun zoneOffset(at: Long): Long = NSTimeZone.localTimeZone.secondsFromGMTForDate(NSDate.dateWithTimeIntervalSince1970(at / 1000.0)) * 1000L

fun formatDay(day: Day, pattern: String, tag: String): String = NSDateFormatter().run {
    locale = NSLocale(tag)
    timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
    dateFormat = pattern
    stringFromDate(NSDate.dateWithTimeIntervalSince1970(day.epoch * 86_400.0))
}

fun oneDecimal(v: Float): String = NSNumberFormatter().run {
    minimumFractionDigits = 1u
    maximumFractionDigits = 1u
    minimumIntegerDigits = 1u
    stringFromNumber(NSNumber(double = v.toDouble())) ?: v.toString()
}

/** 앱 묶음 안의 lang 폴더에서 읽는다. */
fun langFile(tag: String): String? = NSBundle.mainBundle.pathForResource(tag, "tsv", "lang")?.let {
    NSString.stringWithContentsOfFile(it, NSUTF8StringEncoding, null)
}

class NetException(message: String?, cause: Throwable? = null) : Exception(message, cause)

class Answer(val status: Int, val text: String, val location: String?)

/** 뒤에서 오는 조각을 모아 두고, 기다리는 스레드가 꺼내 간다. */
private class Feed : NSObject(), NSURLSessionDataDelegateProtocol {
    private val bell = NSCondition()
    private val parts = ArrayDeque<ByteArray>()
    private var response: NSHTTPURLResponse? = null
    private var ended = false
    private var error: String? = null

    private inline fun <T> locked(work: () -> T): T {
        bell.lock()
        try { return work() } finally { bell.unlock() }
    }

    override fun URLSession(session: NSURLSession, dataTask: NSURLSessionDataTask, didReceiveResponse: NSURLResponse, completionHandler: (NSURLSessionResponseDisposition) -> Unit) {
        locked { response = didReceiveResponse as? NSHTTPURLResponse; bell.broadcast() }
        completionHandler(NSURLSessionResponseAllow)
    }

    override fun URLSession(session: NSURLSession, dataTask: NSURLSessionDataTask, didReceiveData: NSData) {
        locked { parts.addLast(didReceiveData.toBytes()); bell.broadcast() }
    }

    override fun URLSession(session: NSURLSession, task: NSURLSessionTask, didCompleteWithError: NSError?) {
        locked {
            if (response == null) response = task.response as? NSHTTPURLResponse
            error = didCompleteWithError?.localizedDescription
            ended = true
            bell.broadcast()
        }
    }

    override fun URLSession(session: NSURLSession, task: NSURLSessionTask, willPerformHTTPRedirection: NSHTTPURLResponse, newRequest: NSURLRequest, completionHandler: (NSURLRequest?) -> Unit) =
        completionHandler(null)

    fun head(): NSHTTPURLResponse = locked {
        while (response == null && !ended) bell.wait()
        response ?: throw NetException(error)
    }

    /** 다음 조각. 다 받았으면 null. */
    fun next(): ByteArray? = locked {
        while (parts.isEmpty() && !ended) bell.wait()
        parts.removeFirstOrNull() ?: error?.let { throw NetException(it) }
    }
}

fun http(url: String, headers: Map<String, String> = emptyMap(), body: String? = null, readTimeout: Int = 30_000, line: ((String) -> Boolean)? = null): Answer {
    val request = NSMutableURLRequest(NSURL.URLWithString(url) ?: throw NetException("잘못된 주소"))
    request.setTimeoutInterval(readTimeout / 1000.0)
    headers.forEach { (k, v) -> request.setValue(v, forHTTPHeaderField = k) }
    if (body != null) { request.setHTTPMethod("POST"); request.setHTTPBody(body.encodeToByteArray().data()) }
    val feed = Feed()
    // 답이나 로그인 정보가 디스크에 남지 않는 세션.
    val session = NSURLSession.sessionWithConfiguration(NSURLSessionConfiguration.ephemeralSessionConfiguration, feed, null)
    try {
        session.dataTaskWithRequest(request).resume()
        val head = feed.head()
        val status = head.statusCode.toInt()
        if (line != null && status == 200) {
            var rest = ByteArray(0)
            while (true) {
                val part = feed.next() ?: break
                rest += part
                var from = 0
                while (true) {
                    var end = from
                    while (end < rest.size && rest[end] != '\n'.code.toByte()) end++
                    if (end == rest.size) break
                    if (!line(rest.decodeToString(from, end).removeSuffix("\r"))) return Answer(status, "", null)
                    from = end + 1
                }
                rest = rest.copyOfRange(from, rest.size)
            }
            if (rest.isNotEmpty()) line(rest.decodeToString())
            return Answer(status, "", null)
        }
        val all = ArrayList<ByteArray>()
        while (true) all += feed.next() ?: break
        val whole = ByteArray(all.sumOf { it.size })
        all.fold(0) { at, part -> part.copyInto(whole, at); at + part.size }
        return Answer(status, whole.decodeToString(), head.valueForHTTPHeaderField("Location"))
    } finally {
        session.invalidateAndCancel()
    }
}

fun NSData.toBytes(): ByteArray = ByteArray(length.toInt()).also { out -> if (out.isNotEmpty()) out.usePinned { memcpy(it.addressOf(0), bytes, length) } }

fun ByteArray.data(): NSData = if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.convert()) }

fun sha256(bytes: ByteArray): ByteArray {
    val out = UByteArray(32)
    val from = if (bytes.isEmpty()) ByteArray(1) else bytes
    from.usePinned { a -> out.usePinned { b -> CC_SHA256(a.addressOf(0), bytes.size.convert(), b.addressOf(0)) } }
    return out.toByteArray()
}

fun randomBytes(size: Int): ByteArray = ByteArray(size).also { out ->
    check(out.usePinned { SecRandomCopyBytes(kSecRandomDefault, size.convert(), it.addressOf(0)) } == 0) { "난수를 만들지 못함" }
}

fun verifyRs256(n: ByteArray, e: ByteArray, signed: ByteArray, signature: ByteArray): Boolean {
    if (n.isEmpty() || e.isEmpty() || signed.isEmpty() || signature.isEmpty()) return false
    // PKCS#1 공개 키: SEQUENCE { INTEGER n, INTEGER e }
    val der = der(0x30, der(0x02, whole(n)) + der(0x02, whole(e)))
    val options = CFDictionaryCreateMutable(null, 2, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
    CFDictionarySetValue(options, kSecAttrKeyType, kSecAttrKeyTypeRSA)
    CFDictionarySetValue(options, kSecAttrKeyClass, kSecAttrKeyClassPublic)
    val raw = cf(der); val message = cf(signed); val sign = cf(signature)
    val key = SecKeyCreateWithData(raw, options, null)
    try {
        return key != null && SecKeyVerifySignature(key, kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA256, message, sign, null)
    } finally {
        listOf(raw, message, sign, options, key).forEach { if (it != null) CFRelease(it) }
    }
}

private fun cf(b: ByteArray): CFDataRef? = b.usePinned { CFDataCreate(null, it.addressOf(0).reinterpret<UByteVar>(), b.size.convert()) }

/** 맨 앞 비트가 1이면 음수로 읽히므로 0을 하나 붙인다. */
private fun whole(b: ByteArray): ByteArray {
    val short = b.dropWhile { it == 0.toByte() }.toByteArray().ifEmpty { ByteArray(1) }
    return if (short[0] < 0) byteArrayOf(0) + short else short
}

private fun ByteArray.ifEmpty(other: () -> ByteArray) = if (isEmpty()) other() else this

private fun der(tag: Int, body: ByteArray): ByteArray {
    val size = body.size
    val length = when {
        size < 128 -> byteArrayOf(size.toByte())
        size < 256 -> byteArrayOf(0x81.toByte(), size.toByte())
        else -> byteArrayOf(0x82.toByte(), (size shr 8).toByte(), size.toByte())
    }
    return byteArrayOf(tag.toByte()) + length + body
}

class Loopback : AutoCloseable {
    private val door: Int
    val port: Int

    init {
        door = socket(AF_INET, SOCK_STREAM, 0)
        if (door < 0) throw NetException("소켓을 열지 못함")
        port = memScoped {
            val here = alloc<sockaddr_in>()
            here.sin_len = sizeOf<sockaddr_in>().convert()
            here.sin_family = AF_INET.convert()
            here.sin_port = 0u
            // 127.0.0.1을 네트워크 순서로 적은 값.
            here.sin_addr.s_addr = 0x0100007Fu
            val size = alloc<socklen_tVar>().apply { value = sizeOf<sockaddr_in>().convert() }
            if (bind(door, here.ptr.reinterpret(), size.value) != 0 || listen(door, 8) != 0 || getsockname(door, here.ptr.reinterpret(), size.ptr) != 0) {
                platform.posix.close(door)
                throw NetException("소켓을 열지 못함")
            }
            val p = here.sin_port.toInt()
            (p and 0xFF shl 8) or (p shr 8)
        }
    }

    fun once(answer: (String) -> ByteArray) {
        val guest = memScoped {
            val wait = alloc<pollfd>().apply { fd = door; events = POLLIN.convert() }
            if (poll(wait.ptr, 1u, 500) <= 0) return
            accept(door, null, null)
        }
        if (guest < 0) return
        try {
            memScoped {
                val limit = alloc<timeval>().apply { tv_sec = 5; tv_usec = 0 }
                setsockopt(guest, SOL_SOCKET, SO_RCVTIMEO, limit.ptr, sizeOf<timeval>().convert())
                val on = alloc<IntVar>().apply { value = 1 }
                setsockopt(guest, SOL_SOCKET, SO_NOSIGPIPE, on.ptr, sizeOf<IntVar>().convert())
            }
            val got = StringBuilder()
            val part = ByteArray(4096)
            while ("\r\n\r\n" !in got) {
                val n = recv(guest, part.refTo(0), part.size.convert(), 0).toInt()
                if (n <= 0 || got.length > 65_536) return
                got.append(part.decodeToString(0, n))
            }
            val out = answer(got.substring(0, got.indexOf("\r\n")))
            var sent = 0
            while (sent < out.size) {
                val n = out.usePinned { send(guest, it.addressOf(sent), (out.size - sent).convert(), 0) }.toInt()
                if (n <= 0) return
                sent += n
            }
        } finally {
            platform.posix.close(guest)
        }
    }

    override fun close() { platform.posix.close(door) }
}
