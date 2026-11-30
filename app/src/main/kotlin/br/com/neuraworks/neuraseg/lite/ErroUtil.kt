package br.com.neuraworks.neuraseg.lite

import androidx.media3.common.PlaybackException

/** "Source error" sozinho (a mensagem padrão de muitas PlaybackException)
 * não diz nada -- o motivo de verdade geralmente está no errorCodeName
 * e na cadeia de causas (cause). Isso monta um texto útil pra
 * diagnosticar de verdade em vez de um "confira usuário/senha" genérico
 * que pode nem ter nada a ver com o problema real. */
fun descreverErro(error: PlaybackException): String {
    val partes = mutableListOf(error.errorCodeName)
    var causa: Throwable? = error.cause
    var nivel = 0
    while (causa != null && nivel < 4) {
        partes.add("${causa.javaClass.simpleName}: ${causa.message}")
        causa = causa.cause
        nivel++
    }
    return partes.joinToString("\n")
}
