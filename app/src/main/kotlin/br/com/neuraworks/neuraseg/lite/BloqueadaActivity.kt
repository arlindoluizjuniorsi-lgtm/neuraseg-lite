package br.com.neuraworks.neuraseg.lite

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Base64
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** Mostrada quando a licença dessa TV está bloqueada/cancelada --
 * cliente não pagou, então não vê nenhuma câmera, só essa tela. Também
 * é daqui que ele paga: um QR que abre o checkout no CELULAR dele (a TV
 * só mostra a imagem, o pagamento todo acontece no navegador do
 * celular). */
class BloqueadaActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bloqueada)

        val textMensagem = findViewById<TextView>(R.id.textMensagem)
        val btnPagarMp = findViewById<Button>(R.id.btnPagarMp)
        val btnPagarInfinity = findViewById<Button>(R.id.btnPagarInfinity)
        val painelQr = findViewById<LinearLayout>(R.id.painelQr)
        val imgQr = findViewById<ImageView>(R.id.imgQr)
        val textValor = findViewById<TextView>(R.id.textValor)
        val textErroPagamento = findViewById<TextView>(R.id.textErroPagamento)
        val btnTentarDeNovo = findViewById<Button>(R.id.btnTentarDeNovo)

        val empresa = LicencaStore.getEmpresaNome(this)
        if (empresa != null) {
            textMensagem.text = "A licença de $empresa está com pendência. Pague pelo celular abaixo pra liberar na hora, ou fale com quem vendeu o app."
        }

        btnPagarMp.setOnClickListener { gerarPagamento("mp", btnPagarMp, btnPagarInfinity, painelQr, imgQr, textValor, textErroPagamento) }
        btnPagarInfinity.setOnClickListener { gerarPagamento("infinitypay", btnPagarMp, btnPagarInfinity, painelQr, imgQr, textValor, textErroPagamento) }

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

    private fun gerarPagamento(
        gateway: String,
        btnPagarMp: Button,
        btnPagarInfinity: Button,
        painelQr: LinearLayout,
        imgQr: ImageView,
        textValor: TextView,
        textErroPagamento: TextView,
    ) {
        val chave = LicencaStore.getChave(this) ?: return
        textErroPagamento.visibility = TextView.GONE
        btnPagarMp.isEnabled = false
        btnPagarInfinity.isEnabled = false
        lifecycleScope.launch {
            try {
                val resposta = ApiLicenca.gerarPagamento(chave, LicencaStore.fingerprint(this@BloqueadaActivity), gateway)
                val bytes = Base64.decode(resposta.qrBase64, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                imgQr.setImageBitmap(bitmap)
                textValor.text = "R$ %.2f".format(resposta.valor)
                painelQr.visibility = LinearLayout.VISIBLE
            } catch (e: LicencaException) {
                textErroPagamento.text = e.message ?: "Não consegui gerar o pagamento agora."
                textErroPagamento.visibility = TextView.VISIBLE
            } catch (e: Exception) {
                textErroPagamento.text = "Sem conexão pra gerar o pagamento agora. Tente de novo."
                textErroPagamento.visibility = TextView.VISIBLE
            } finally {
                btnPagarMp.isEnabled = true
                btnPagarInfinity.isEnabled = true
            }
        }
    }
}
