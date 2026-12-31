@file:OptIn(ExperimentalForeignApi::class)

package java.io

import com.kokomasoft.mongle.platform.Files
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.Foundation.NSFileManager
import platform.posix.getenv

/** WordsTest가 소스에서 문장을 모을 때 쓰는 만큼만. app 폴더의 자리는 빌드가 알려 준다. */
class File(path: String) {
    private val at = if (path.startsWith("/")) path else getenv("APP_DIR")!!.toKString() + "/" + path
    val extension get() = at.substringAfterLast('.', "")
    val isDirectory get() = NSFileManager.defaultManager.enumeratorAtPath(at)?.nextObject() != null
    fun readText() = Files.read(at)!!.decodeToString()
    fun walk(): Sequence<File> = NSFileManager.defaultManager.subpathsAtPath(at).orEmpty().asSequence().map { File("$at/$it") }
}
