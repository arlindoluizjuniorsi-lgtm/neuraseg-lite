package br.com.neuraworks.neuraseg.lite

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

/** Varre a rede local atrás de algo respondendo na porta RTSP (554) --
 * ajuda a achar o IP do DVR sem digitar, mas não prova sozinho que é um
 * DVR de verdade (qualquer coisa com essa porta aberta aparece aqui).
 * Usuário/senha sempre precisam ser digitados depois -- isso nenhuma
 * busca automática resolve. */
object NetworkDiscovery {

    private const val PORTA_RTSP = 554
    private const val TIMEOUT_MS = 350

    private fun baseDaRedeLocal(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (endereco in iface.interfaceAddresses) {
                    val ip = endereco.address
                    if (ip is Inet4Address && !ip.isLoopbackAddress) {
                        val partes = ip.hostAddress?.split(".") ?: continue
                        if (partes.size == 4) return "${partes[0]}.${partes[1]}.${partes[2]}."
                    }
                }
            }
        } catch (e: Exception) { /* sem rede -- só não acha nada */ }
        return null
    }

    private fun portaAberta(ip: String): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, PORTA_RTSP), TIMEOUT_MS)
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    /** Lista de IPs com a porta RTSP (554) aberta na sub-rede local. */
    suspend fun buscar(): List<String> = withContext(Dispatchers.IO) {
        val base = baseDaRedeLocal() ?: return@withContext emptyList()
        coroutineScope {
            (1..254).map { octeto ->
                async { "$base$octeto" to portaAberta("$base$octeto") }
            }.awaitAll().filter { it.second }.map { it.first }
        }
    }
}
