package br.com.neuraworks.neuraseg.lite

import android.content.Context
import android.provider.Settings

/** Guarda o estado da licença do NeuraSeg Lite nesse aparelho. A chave
 * trava no fingerprint do device (ANDROID_ID) do lado do servidor --
 * não dá pra usar a mesma chave em duas TVs. max_canais vem de acordo
 * com o plano contratado (4, 8, 12...), não é um valor fixo no app. */
object LicencaStore {
    private const val FILE = "neuraseg_lite_licenca"
    private const val CHAVE = "chave"
    private const val STATUS = "status"
    private const val MAX_CANAIS = "max_canais"
    private const val EMPRESA_NOME = "empresa_nome"
    private const val ULTIMA_VERIFICACAO_EM = "ultima_verificacao_em"

    private const val MAX_CANAIS_PADRAO = 4

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** ANDROID_ID: estável enquanto o app não é reinstalado/aparelho não
     * é resetado de fábrica -- é exatamente o que precisamos pra travar
     * a licença num aparelho só, igual o NeuraDesk Remote já faz. */
    fun fingerprint(context: Context): String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "desconhecido"

    fun getChave(context: Context): String? = prefs(context).getString(CHAVE, null)

    fun getStatus(context: Context): String = prefs(context).getString(STATUS, "pendente") ?: "pendente"

    fun getMaxCanais(context: Context): Int = prefs(context).getInt(MAX_CANAIS, MAX_CANAIS_PADRAO)

    fun getEmpresaNome(context: Context): String? = prefs(context).getString(EMPRESA_NOME, null)

    fun estaBloqueada(context: Context): Boolean = getStatus(context) in setOf("bloqueada", "cancelada")

    fun precisaVerificar(context: Context): Boolean {
        val ultima = prefs(context).getLong(ULTIMA_VERIFICACAO_EM, 0L)
        return System.currentTimeMillis() - ultima > 20 * 60 * 60 * 1000L // ~1x/dia, igual o NeuraSeg
    }

    fun salvarAtivacao(context: Context, chave: String, status: String, maxCanais: Int, empresaNome: String?) {
        prefs(context).edit()
            .putString(CHAVE, chave)
            .putString(STATUS, status)
            .putInt(MAX_CANAIS, maxCanais)
            .putString(EMPRESA_NOME, empresaNome)
            .putLong(ULTIMA_VERIFICACAO_EM, System.currentTimeMillis())
            .apply()
    }

    fun salvarVerificacao(context: Context, status: String, maxCanais: Int) {
        prefs(context).edit()
            .putString(STATUS, status)
            .putInt(MAX_CANAIS, maxCanais)
            .putLong(ULTIMA_VERIFICACAO_EM, System.currentTimeMillis())
            .apply()
    }
}
