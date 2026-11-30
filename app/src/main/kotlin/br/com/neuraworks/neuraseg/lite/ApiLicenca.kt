package br.com.neuraworks.neuraseg.lite

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val URL_LICENCAS = "https://app.creativeinfra.com.br"

data class RespostaLicenca(val status: String, val maxCanais: Int, val empresaNome: String?)

class LicencaException(message: String, val codigoHttp: Int = 0) : Exception(message)

/** Fala com o NeuraBusiness (sistema de licenças/revenda) pra ativar e
 * confirmar a licença dessa TV -- não tem nada a ver com o DVR, que é
 * conexão direta e local; isso aqui só controla se o cliente pagou. */
object ApiLicenca {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun chamar(caminho: String, chave: String, fingerprint: String): RespostaLicenca {
        val corpo = JSONObject().put("chave", chave).put("fingerprint", fingerprint).toString()
            .toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url("$URL_LICENCAS$caminho").post(corpo).build()
        val resp = client.newCall(req).execute()
        val json = JSONObject(resp.body?.string() ?: "{}")
        if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
            throw LicencaException(json.optString("erro", "erro desconhecido"), resp.code)
        }
        return RespostaLicenca(
            status = json.optString("status", json.optString("situacao", "ativa")),
            maxCanais = json.optInt("max_canais", 4),
            empresaNome = if (json.has("empresa_nome")) json.getString("empresa_nome") else null,
        )
    }

    suspend fun ativar(chave: String, fingerprint: String): RespostaLicenca =
        withContext(Dispatchers.IO) { chamar("/api/licencas-neuraseg-lite/ativar", chave, fingerprint) }

    suspend fun verificar(chave: String, fingerprint: String): RespostaLicenca =
        withContext(Dispatchers.IO) { chamar("/api/licencas-neuraseg-lite/verificar", chave, fingerprint) }
}
