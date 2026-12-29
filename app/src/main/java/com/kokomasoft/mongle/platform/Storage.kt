package com.kokomasoft.mongle.platform

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import android.util.Log
import com.kokomasoft.mongle.core.PetState
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** 펫 한 마리를 JSON 파일 하나로 저장한다. 쓰는 도중 꺼져도 이전 파일이 남는다. */
class PetStore(context: Context) {
    private val path = File(context.filesDir, "pet.json")
    private val file = AtomicFile(path)
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): PetState? = try {
        json.decodeFromString<PetState>(file.readFully().decodeToString())
    } catch (e: FileNotFoundException) {
        null
    } catch (e: SerializationException) {
        // 못 읽는 저장본은 덮어쓰지 않고 옆에 남겨 둔다.
        Log.e("PetStore", "저장 파일을 읽지 못함", e)
        path.copyTo(File(path.parentFile, "pet.broken.json"), overwrite = true)
        null
    }

    /** 저장해 둔 그대로. 없으면 FileNotFoundException. */
    fun bytes(): ByteArray = file.readFully()

    /** 이사 온 파일을 읽는다. 펫 파일이 아니면 null. */
    fun read(from: java.io.InputStream): PetState? = try {
        json.decodeFromString<PetState>(from.readBytes().decodeToString())
    } catch (e: IllegalArgumentException) {
        null
    }

    fun save(state: PetState?) {
        if (state == null) { file.delete(); return }
        val out = file.startWrite()
        try {
            out.write(json.encodeToString(state).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: java.io.IOException) {
            Log.e("PetStore", "저장 실패", e)
            file.failWrite(out)
        }
    }

    companion object {
        /** 앱과 홈 화면의 펫이 한 줄로 서서 쓴다. 나중에 맡긴 것이 늘 마지막에 남는다. */
        private val io = java.util.concurrent.Executors.newSingleThreadExecutor()

        /** 맡겨 둔 저장이 끝난 다음에 한다. */
        fun then(work: () -> Unit) = io.execute(work)

        fun later(context: Context, state: PetState?) = io.execute {
            PetStore(context).save(state)
            PetWidget.refresh(context, state)
        }
    }
}

/** API 키와 로그인 토큰은 Android Keystore의 키로 암호화해 둔다. */
class KeyVault(context: Context) {
    private val prefs = context.getSharedPreferences("vault", Context.MODE_PRIVATE)

    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
            )
            generateKey()
        }
    }

    fun read(name: String): String? {
        val saved = prefs.getString(name, null) ?: return null
        return try {
            val (iv, body) = saved.split(":").map { Base64.decode(it, Base64.NO_WRAP) }
            Cipher.getInstance(MODE).run {
                init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, iv))
                doFinal(body).decodeToString()
            }
        } catch (e: GeneralSecurityException) {
            Log.w("KeyVault", "저장된 키를 풀 수 없어 지움", e)
            write(name, null)
            null
        }
    }

    fun write(name: String, value: String?) {
        if (value == null) { prefs.edit().remove(name).apply(); return }
        val c = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, secret()) }
        val body = c.doFinal(value.encodeToByteArray())
        prefs.edit().putString(name, "${Base64.encodeToString(c.iv, Base64.NO_WRAP)}:${Base64.encodeToString(body, Base64.NO_WRAP)}").apply()
    }

    private companion object {
        const val ALIAS = "mongle_api_key"
        const val MODE = "AES/GCM/NoPadding"
    }
}
