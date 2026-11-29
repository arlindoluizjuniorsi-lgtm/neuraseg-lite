package br.com.neuraworks.neuraseg.lite

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DvrLocal(
    val id: String,
    val nome: String,
    val host: String,
    val porta: Int,
    val usuario: String,
    val senha: String,
    val canais: Int,
    val subtipo: Int = 1, // 0 = principal, 1 = extra (substream, mais compatível)
) {
    /** Mesma convenção de URL do NeuraSeg (dahua.py: url_rtsp) -- DVRs
     * Dahua/Intelbras entendem esse caminho padrão. */
    fun urlRtsp(canal: Int): String {
        val usuarioCodificado = java.net.URLEncoder.encode(usuario, "UTF-8")
        val senhaCodificada = java.net.URLEncoder.encode(senha, "UTF-8")
        return "rtsp://$usuarioCodificado:$senhaCodificada@$host:$porta/cam/realmonitor?channel=$canal&subtype=$subtipo"
    }
}

/** Guarda os DVRs cadastrados direto no aparelho -- sem nenhum servidor
 * central (é exatamente o ponto do "modo lite"). Senha fica em
 * EncryptedSharedPreferences, não em texto puro. */
object DvrStore {
    private const val FILE = "neuraseg_lite_dvrs"
    private const val CHAVE_LISTA = "lista"

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        FILE,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun listar(context: Context): List<DvrLocal> {
        val texto = prefs(context).getString(CHAVE_LISTA, "[]") ?: "[]"
        val array = JSONArray(texto)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            DvrLocal(
                id = o.getString("id"),
                nome = o.getString("nome"),
                host = o.getString("host"),
                porta = o.getInt("porta"),
                usuario = o.getString("usuario"),
                senha = o.getString("senha"),
                canais = o.getInt("canais"),
                subtipo = o.optInt("subtipo", 1),
            )
        }
    }

    private fun salvarLista(context: Context, lista: List<DvrLocal>) {
        val array = JSONArray()
        lista.forEach { dvr ->
            array.put(
                JSONObject()
                    .put("id", dvr.id)
                    .put("nome", dvr.nome)
                    .put("host", dvr.host)
                    .put("porta", dvr.porta)
                    .put("usuario", dvr.usuario)
                    .put("senha", dvr.senha)
                    .put("canais", dvr.canais)
                    .put("subtipo", dvr.subtipo),
            )
        }
        prefs(context).edit().putString(CHAVE_LISTA, array.toString()).apply()
    }

    fun adicionar(context: Context, dvr: DvrLocal): DvrLocal {
        val comId = if (dvr.id.isBlank()) dvr.copy(id = UUID.randomUUID().toString()) else dvr
        val atual = listar(context).toMutableList()
        val indice = atual.indexOfFirst { it.id == comId.id }
        if (indice >= 0) atual[indice] = comId else atual.add(comId)
        salvarLista(context, atual)
        return comId
    }

    fun remover(context: Context, id: String) {
        salvarLista(context, listar(context).filter { it.id != id })
    }
}
