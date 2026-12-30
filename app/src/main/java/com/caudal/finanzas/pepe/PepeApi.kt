package com.caudal.finanzas.pepe

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Fallo que se le puede enseñar al usuario tal cual. */
class PepeError(message: String) : Exception(message)

/** Por dónde habla Pepe (en las pruebas, uno de mentira). */
fun interface PepeTransport { suspend fun send(body: JSONObject): JSONObject }

/**
 * La API de Claude por HTTP con el OkHttp que ya lleva la app: el kit oficial de Java pesa 56 MB y casi doblaría la APK.
 */
class PepeApi(private val key: () -> String?) : PepeTransport {
    private val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(180, TimeUnit.SECONDS).build()

    private fun request(path: String, key: String) = Request.Builder().url("https://api.anthropic.com/v1/$path")
        .header("x-api-key", key).header("anthropic-version", "2026-10-21")

    override suspend fun send(body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val k = key() ?: throw PepeError("No encuentro tu clave. Vuelve a pegarla en Ajustes → La vaca con IA.")
        val req = request("messages", k).header("anthropic-beta", "server-side-fallback-2026-07-01")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        var tries = 0
        while (true) {
            val (code, text) = call(req)
            if (code in 200..299) return@withContext JSONObject(text)
            if ((code == 429 || code >= 500) && tries < 2) { delay(1500L shl tries); tries++; continue }
            throw PepeError(explain(code, text))
        }
        @Suppress("UNREACHABLE_CODE") throw IllegalStateException()
    }

    /** Comprueba la clave sin gastar nada (solo pregunta por el modelo). Null = vale. */
    suspend fun check(candidate: String, model: PepeModel): String? = withContext(Dispatchers.IO) {
        try {
            val (code, text) = call(request("models/${model.id}", candidate.trim()).build())
            if (code in 200..299) null else explain(code, text)
        } catch (e: PepeError) { e.message }
    }

    private fun call(req: Request): Pair<Int, String> = try {
        http.newCall(req).execute().use { it.code to it.body?.string().orEmpty() }
    } catch (e: IOException) { throw PepeError("No hay conexión con la IA. Mira tu internet y prueba otra vez.") }

    companion object {
        fun explain(code: Int, body: String): String {
            val msg = runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrDefault("")
            return when {
                "credit balance" in msg || code == 402 -> "Tu cuenta de la API no tiene saldo. Añádelo en platform.claude.com."
                code == 401 -> "La clave no vale o la has borrado. Cámbiala en Ajustes → La vaca con IA."
                code == 403 -> "Esa clave no tiene permiso para usar este modelo."
                code == 429 -> "Demasiadas preguntas seguidas. Espera un minuto."
                code >= 500 -> "El servicio está saturado. Prueba en un rato."
                else -> "No he podido contestar (error $code)" + if (msg.isNotBlank()) ": ${msg.take(200)}" else "."
            }
        }
    }
}
