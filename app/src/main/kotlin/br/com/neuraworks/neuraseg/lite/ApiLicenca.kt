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
data class RespostaPagamento(val link: String, val qrBase64: String, val valor: Double)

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

    /** Pede um link+QR de pagamento (Mercado Pago ou InfinitePay) pra essa
     * licença -- o cliente escaneia com o celular e paga lá; a tela da TV
     * não participa do pagamento em si. */
    suspend fun gerarPagamento(chave: String, fingerprint: String, gateway: String): RespostaPagamento =
        withContext(Dispatchers.IO) {
            val corpo = JSONObject()
                .put("chave", chave)
                .put("fingerprint", fingerprint)
                .put("gateway", gateway)
                .toString()
                .toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url("$URL_LICENCAS/api/licencas-neuraseg-lite/pagamento").post(corpo).build()
            val resp = client.newCall(req).execute()
            val json = JSONObject(resp.body?.string() ?: "{}")
            if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                throw LicencaException(json.optString("erro", "erro desconhecido"), resp.code)
            }
            RespostaPagamento(
                link = json.getString("link"),
                qrBase64 = json.getString("qr_base64"),
                valor = json.optDouble("valor", 0.0),
            )
        }
}
