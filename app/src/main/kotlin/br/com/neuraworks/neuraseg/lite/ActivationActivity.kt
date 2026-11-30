package br.com.neuraworks.neuraseg.lite

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** Primeira tela do app, antes de qualquer DVR -- sem uma chave ativa, o
 * app não serve pra nada (é assim que o NeuraSeg Lite é vendido: cada
 * TV precisa da sua própria chave, de acordo com o plano contratado). */
class ActivationActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_activation)

        val editChave = findViewById<EditText>(R.id.editChave)
        val textErro = findViewById<TextView>(R.id.textErro)
        val btnAtivar = findViewById<Button>(R.id.btnAtivar)

        btnAtivar.setOnClickListener {
            val chave = editChave.text.toString().trim().uppercase()
            if (chave.isEmpty()) {
                textErro.text = "Digite a chave de ativação."
                textErro.visibility = TextView.VISIBLE
                return@setOnClickListener
            }
            textErro.visibility = TextView.GONE
            btnAtivar.isEnabled = false
            btnAtivar.text = "Ativando..."

            lifecycleScope.launch {
                try {
                    val resposta = ApiLicenca.ativar(chave, LicencaStore.fingerprint(this@ActivationActivity))
                    LicencaStore.salvarAtivacao(
                        this@ActivationActivity, chave, resposta.status, resposta.maxCanais, resposta.empresaNome,
                    )
                    startActivity(Intent(this@ActivationActivity, MainActivity::class.java))
                    finish()
                } catch (e: LicencaException) {
                    textErro.text = e.message ?: "Não foi possível ativar."
                    textErro.visibility = TextView.VISIBLE
                } catch (e: Exception) {
                    textErro.text = "Sem conexão com a internet pra ativar. Tente de novo."
                    textErro.visibility = TextView.VISIBLE
                } finally {
                    btnAtivar.isEnabled = true
                    btnAtivar.text = "Ativar"
                }
            }
        }
    }
}
