package com.caudal.finanzas.pepe

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.KeyStore
import java.time.YearMonth
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Los modelos que puede usar Pepe. Precios en dólares por millón de palabras-ficha (tokens). */
enum class PepeModel(
    val id: String, val label: String, val about: String,
    val input: Double, val output: Double, val cacheRead: Double, val cacheWrite: Double,
    /** Si el modelo rechaza algo, la API puede pasárselo a otro. Haiku no lo tiene. */
    val fallbacks: Boolean = true,
    /** Cuánto se encarece todo cuando se mandan más de 100.000 tokens. */
    val longPrompt: Double = 1.0,
) {
    OPUS("claude-opus-5-6", "Opus", "El que mejor entiende. Unos 3 céntimos por pregunta.", 4.0, 20.0, 0.2, 5.0),
    SONNET("claude-sonnet-5-6", "Sonnet", "Equilibrado, para el día a día. Entre 1 y 2 céntimos por pregunta.", 2.0, 10.0, 0.1, 2.5),
    HAIKU("claude-haiku-5-5", "Haiku", "El más barato, menos de 0,1 céntimos por pregunta. Se puede liar más si le pides algo complicado.", 0.1, 0.5, 0.01, 0.125, fallbacks = false, longPrompt = 5.0),
}

data class PepeConfig(val hasKey: Boolean = false, val model: PepeModel = PepeModel.OPUS, val spentThisMonth: Double = 0.0)

/**
 * La clave de la API la pega Pablo en Ajustes. Se guarda cifrada con una llave del almacén seguro de Android
 * (no sale del móvil, no está en la app ni en las copias de seguridad) y se puede borrar cuando quieras.
 */
class PepeKey(context: Context) {
    private val prefs = context.getSharedPreferences("pepe", Context.MODE_PRIVATE)
    private val _config = MutableStateFlow(read())
    val config: StateFlow<PepeConfig> = _config

    private fun month() = YearMonth.now().toString()
    private fun read() = PepeConfig(
        hasKey = prefs.contains("key"),
        model = PepeModel.entries.firstOrNull { it.name == prefs.getString("model", null) } ?: PepeModel.OPUS,
        spentThisMonth = if (prefs.getString("spentMonth", null) == month()) prefs.getFloat("spent", 0f).toDouble() else 0.0,
    )

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
            )
        }.generateKey()
    }

    /** Guarda la clave cifrada. Devuelve false si el móvil no deja (entonces no se guarda nada). */
    fun save(key: String): Boolean = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secret()) }
        val data = c.doFinal(key.trim().toByteArray())
        prefs.edit().putString("key", Base64.encodeToString(data, Base64.NO_WRAP)).putString("iv", Base64.encodeToString(c.iv, Base64.NO_WRAP)).apply()
        _config.value = read()
    }.isSuccess

    fun load(): String? = runCatching {
        val data = Base64.decode(prefs.getString("key", null) ?: return null, Base64.NO_WRAP)
        val iv = Base64.decode(prefs.getString("iv", null) ?: return null, Base64.NO_WRAP)
        String(Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, iv)) }.doFinal(data))
    }.getOrNull()

    fun delete() { prefs.edit().remove("key").remove("iv").apply(); _config.value = read() }
    fun setModel(m: PepeModel) { prefs.edit().putString("model", m.name).apply(); _config.value = read() }
    fun addSpent(dollars: Double) {
        prefs.edit().putString("spentMonth", month()).putFloat("spent", (read().spentThisMonth + dollars).toFloat()).apply()
        _config.value = read()
    }

    companion object {
        private const val ALIAS = "pepe_api"
        /** Una clave normal de Anthropic. Las de administrador no valen (y no conviene tenerlas en el móvil). */
        fun looksValid(key: String) = key.trim().let { it.startsWith("sk-ant-") && !it.startsWith("sk-ant-admin") && it.length >= 40 && it.none(Char::isWhitespace) }
    }
}
