package br.com.neuraworks.neuraseg.lite

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val proximaTela = if (DvrStore.listar(this).isEmpty()) {
            Intent(this, AddDvrActivity::class.java)
        } else {
            Intent(this, DvrListActivity::class.java)
        }
        startActivity(proximaTela)
        finish()
    }
}
