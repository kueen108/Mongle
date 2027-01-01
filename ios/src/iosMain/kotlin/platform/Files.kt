@file:OptIn(ExperimentalForeignApi::class)

package com.kokomasoft.mongle.platform

import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.port.data
import com.kokomasoft.mongle.port.toBytes
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSLog
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.dispatch_after
import platform.darwin.dispatch_async
import platform.darwin.dispatch_time
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

/** 위젯과 함께 읽고 쓰는 곳. */
const val GROUP = "group.com.kokomasoft.mongle"

fun onMain(work: () -> Unit) = dispatch_async(dispatch_get_main_queue(), work)
/** Runs [work] on the main thread after [seconds]. */
fun later(seconds: Double, work: () -> Unit) = dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (seconds * 1e9).toLong()), dispatch_get_main_queue(), work)
fun aside(work: () -> Unit) = dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u), work)

object Files {
    val home: String by lazy {
        val dir = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
        folder(dir)
    }
    /** App Group을 쓸 수 없으면 null. 그러면 위젯만 비어 있고 앱은 그대로 돈다. */
    val shared: String? by lazy { NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier(GROUP)?.path?.let { folder("$it/glance") } }
    val temp: String get() = NSTemporaryDirectory().trimEnd('/')

    private fun folder(path: String) = path.also { NSFileManager.defaultManager.createDirectoryAtPath(it, true, null, null) }

    fun read(path: String): ByteArray? = NSData.dataWithContentsOfFile(path)?.toBytes()
    /** 다 쓴 다음에 바꿔치기하므로 도중에 꺼져도 이전 파일이 남는다. */
    fun write(path: String, bytes: ByteArray): Boolean = bytes.data().writeToFile(path, true)
    fun delete(path: String) { NSFileManager.defaultManager.removeItemAtPath(path, null) }
    fun list(path: String): List<String> = NSFileManager.defaultManager.contentsOfDirectoryAtPath(path, null).orEmpty().map { it as String }
}

/** 펫 한 마리를 JSON 파일 하나로 저장한다. */
object PetStore {
    private val path get() = Files.home + "/pet.json"
    private val json = Json { ignoreUnknownKeys = true }
    /** 한 줄로 서서 쓴다. 나중에 맡긴 것이 늘 마지막에 남는다. */
    private val line = dispatch_queue_create("com.kokomasoft.mongle.save", null)

    fun load(): PetState? {
        val saved = Files.read(path) ?: return null
        return try {
            json.decodeFromString<PetState>(saved.decodeToString())
        } catch (e: SerializationException) {
            // 못 읽는 저장본은 덮어쓰지 않고 옆에 남겨 둔다.
            NSLog("저장 파일을 읽지 못함")
            Files.write(Files.home + "/pet.broken.json", saved)
            null
        }
    }

    /** 이사 온 파일을 읽는다. 펫 파일이 아니면 null. */
    fun read(bytes: ByteArray): PetState? = try { json.decodeFromString<PetState>(bytes.decodeToString()) } catch (e: IllegalArgumentException) { null }

    fun later(state: PetState?) = then {
        if (state == null) Files.delete(path)
        else if (!Files.write(path, json.encodeToString(state).encodeToByteArray())) NSLog("저장 실패")
    }

    fun bytes(): ByteArray? = Files.read(path)

    /** 맡겨 둔 저장이 끝난 다음에 한다. */
    fun then(work: () -> Unit) = dispatch_async(line, work)
}
