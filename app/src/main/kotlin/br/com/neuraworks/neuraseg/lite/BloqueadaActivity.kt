package br.com.neuraworks.neuraseg.lite

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** Mostrada quando a licença dessa TV está bloqueada/cancelada --
 * cliente não pagou, então não vê nenhuma câmera, só essa tela. */
class BloqueadaActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bloqueada)

        val textMensagem = findViewById<TextView>(R.id.textMensagem)
        val btnTentarDeNovo = findViewById<Button>(R.id.btnTentarDeNovo)

        val empresa = LicencaStore.getEmpresaNome(this)
        if (empresa != null) {
            textMensagem.text = "A licença de $empresa está bloqueada por pendência. Fale com quem vendeu o app pra regularizar."
        }

        btnTentarDeNovo.setOnClickListener {
            val chave = LicencaStore.getChave(this) ?: return@setOnClickListener
            btnTentarDeNovo.isEnabled = false
            lifecycleScope.launch {
                try {
                    val resposta = ApiLicenca.verificar(chave, LicencaStore.fingerprint(this@BloqueadaActivity))
                    LicencaStore.salvarVerificacao(this@BloqueadaActivity, resposta.status, resposta.maxCanais)
                    if (!LicencaStore.estaBloqueada(this@BloqueadaActivity)) {
                        startActivity(Intent(this@BloqueadaActivity, MainActivity::class.java))
                        finish()
                        return@launch
                    }
                } catch (e: Exception) { /* continua bloqueada/offline -- segue na mesma tela */ }
                btnTentarDeNovo.isEnabled = true
            }
        }
    }
}
