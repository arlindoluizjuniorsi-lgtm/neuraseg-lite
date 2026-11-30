package br.com.neuraworks.neuraseg.lite

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val chave = LicencaStore.getChave(this)
        if (chave == null) {
            startActivity(Intent(this, ActivationActivity::class.java))
            finish()
            return
        }

        if (LicencaStore.estaBloqueada(this)) {
            startActivity(Intent(this, BloqueadaActivity::class.java))
            finish()
            return
        }

        // Reverifica em segundo plano, ~1x/dia -- se der bloqueada agora,
        // só vale na PRÓXIMA abertura do app (não interrompe quem já tá
        // vendo as câmeras). Sem internet no momento, só ignora e segue
        // com o último estado salvo, igual o NeuraSeg do servidor faz.
        if (LicencaStore.precisaVerificar(this)) {
            lifecycleScope.launch {
                try {
                    val resposta = ApiLicenca.verificar(chave, LicencaStore.fingerprint(this@MainActivity))
                    LicencaStore.salvarVerificacao(this@MainActivity, resposta.status, resposta.maxCanais)
                } catch (e: Exception) { /* offline -- tenta de novo na próxima vez */ }
            }
        }

        val proximaTela = if (DvrStore.listar(this).isEmpty()) {
            Intent(this, AddDvrActivity::class.java)
        } else {
            Intent(this, DvrListActivity::class.java)
        }
        startActivity(proximaTela)
        finish()
    }
}
