package br.com.neuraworks.neuraseg.lite

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class AddDvrActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_dvr)

        val btnBuscar = findViewById<Button>(R.id.btnBuscar)
        val textBusca = findViewById<TextView>(R.id.textBusca)
        val listaEncontrados = findViewById<LinearLayout>(R.id.listaEncontrados)
        val editNome = findViewById<EditText>(R.id.editNome)
        val editHost = findViewById<EditText>(R.id.editHost)
        val editPorta = findViewById<EditText>(R.id.editPorta)
        val editUsuario = findViewById<EditText>(R.id.editUsuario)
        val editSenha = findViewById<EditText>(R.id.editSenha)
        val editCanais = findViewById<EditText>(R.id.editCanais)
        val textErro = findViewById<TextView>(R.id.textErro)
        val btnSalvar = findViewById<Button>(R.id.btnSalvar)

        editPorta.setText("554")

        btnBuscar.setOnClickListener {
            listaEncontrados.removeAllViews()
            textBusca.text = "Procurando na rede local..."
            textBusca.visibility = TextView.VISIBLE
            lifecycleScope.launch {
                val encontrados = NetworkDiscovery.buscar()
                if (encontrados.isEmpty()) {
                    textBusca.text = "Nada encontrado automaticamente -- preencha manualmente abaixo."
                } else {
                    textBusca.text = "Encontrado(s) -- toque pra usar o IP:"
                    encontrados.forEach { ip ->
                        val botao = Button(this@AddDvrActivity)
                        botao.text = ip
                        botao.isAllCaps = false
                        botao.setBackgroundResource(R.drawable.item_focus_bg)
                        botao.setTextColor(resources.getColor(R.color.text, theme))
                        botao.gravity = Gravity.CENTER
                        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                        params.bottomMargin = 8
                        botao.layoutParams = params
                        botao.setOnClickListener { editHost.setText(ip) }
                        listaEncontrados.addView(botao)
                    }
                }
            }
        }

        btnSalvar.setOnClickListener {
            val nome = editNome.text.toString().trim().ifEmpty { "DVR" }
            val host = editHost.text.toString().trim()
            val porta = editPorta.text.toString().trim().toIntOrNull() ?: 554
            val usuario = editUsuario.text.toString().trim()
            val senha = editSenha.text.toString()
            val canais = editCanais.text.toString().trim().toIntOrNull() ?: 0

            if (host.isEmpty() || usuario.isEmpty() || canais <= 0) {
                textErro.text = "Preencha ao menos IP, usuário e quantidade de canais."
                textErro.visibility = TextView.VISIBLE
                return@setOnClickListener
            }

            DvrStore.adicionar(
                this,
                DvrLocal(id = "", nome = nome, host = host, porta = porta, usuario = usuario, senha = senha, canais = canais),
            )
            startActivity(Intent(this, DvrListActivity::class.java))
            finish()
        }
    }
}
