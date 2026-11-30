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

        // Abertura "fria" do app (reiniciou, foi reaberto depois de
        // fechado) -- sempre confere de verdade com o servidor antes de
        // decidir pra onde ir, pra um bloqueio recente já valer na hora.
        // Sem internet no momento, cai pro último estado salvo (não
        // trava o app por causa de rede).
        lifecycleScope.launch {
            try {
                val resposta = ApiLicenca.verificar(chave, LicencaStore.fingerprint(this@MainActivity))
                LicencaStore.salvarVerificacao(this@MainActivity, resposta.status, resposta.maxCanais)
            } catch (e: Exception) { /* offline -- usa o último estado salvo */ }

            if (LicencaStore.estaBloqueada(this@MainActivity)) {
                startActivity(Intent(this@MainActivity, BloqueadaActivity::class.java))
                finish()
                return@launch
            }

            val proximaTela = if (DvrStore.listar(this@MainActivity).isEmpty()) {
                Intent(this@MainActivity, AddDvrActivity::class.java)
            } else {
                Intent(this@MainActivity, DvrListActivity::class.java)
            }
            startActivity(proximaTela)
            finish()
        }
    }
}
