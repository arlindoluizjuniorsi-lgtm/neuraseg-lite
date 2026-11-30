package br.com.neuraworks.neuraseg.lite

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

private sealed class ItemLista {
    data class Cabecalho(val dvr: DvrLocal) : ItemLista()
    data class CanalItem(val dvr: DvrLocal, val canal: Int) : ItemLista()
}

class DvrListActivity : AppCompatActivity() {

    private var modoSelecao = false
    private val selecionados = LinkedHashSet<Pair<String, Int>>() // (dvrId, canal)
    private lateinit var adapter: ListaAdapter
    private lateinit var btnSelecionar: Button
    private lateinit var btnVerMosaico: Button
    private var dvrs: List<DvrLocal> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dvr_list)
        carregar()
    }

    override fun onResume() {
        super.onResume()
        if (LicencaStore.estaBloqueada(this)) {
            startActivity(Intent(this, BloqueadaActivity::class.java))
            finish()
            return
        }
        carregar() // pode ter voltado de "Adicionar DVR" com um novo

        // Reconfere com o servidor (throttled, ver LicencaStore) toda vez
        // que essa tela volta a ficar em primeiro plano -- sem precisar
        // fechar e reabrir o app pra um bloqueio recente valer.
        lifecycleScope.launch {
            LicencaStore.revalidarSeNecessario(this@DvrListActivity)
            if (LicencaStore.estaBloqueada(this@DvrListActivity)) {
                startActivity(Intent(this@DvrListActivity, BloqueadaActivity::class.java))
                finish()
            }
        }
    }

    private fun carregar() {
        dvrs = DvrStore.listar(this)
        val recycler = findViewById<RecyclerView>(R.id.recyclerCanais)
        val textVazio = findViewById<TextView>(R.id.textVazio)
        btnSelecionar = findViewById(R.id.btnSelecionar)
        btnVerMosaico = findViewById(R.id.btnVerMosaico)
        val btnAdicionar = findViewById<Button>(R.id.btnAdicionar)
        recycler.layoutManager = LinearLayoutManager(this)

        btnAdicionar.setOnClickListener { startActivity(Intent(this, AddDvrActivity::class.java)) }

        if (dvrs.isEmpty()) {
            textVazio.visibility = TextView.VISIBLE
            recycler.visibility = RecyclerView.GONE
            btnSelecionar.visibility = Button.GONE
            btnVerMosaico.visibility = Button.GONE
            return
        }
        textVazio.visibility = TextView.GONE
        recycler.visibility = RecyclerView.VISIBLE
        btnSelecionar.visibility = Button.VISIBLE

        btnSelecionar.setOnClickListener {
            modoSelecao = !modoSelecao
            btnSelecionar.text = if (modoSelecao) "Cancelar seleção" else "Selecionar p/ mosaico"
            adapter.notifyDataSetChanged()
            atualizarBotaoMosaico()
        }
        btnVerMosaico.setOnClickListener { abrirMosaico() }

        val itens = mutableListOf<ItemLista>()
        for (dvr in dvrs) {
            itens.add(ItemLista.Cabecalho(dvr))
            for (canal in 1..dvr.canais) itens.add(ItemLista.CanalItem(dvr, canal))
        }

        adapter = ListaAdapter(
            itens = itens,
            selecionados = selecionados,
            emModoSelecao = { modoSelecao },
            aoClicar = { dvr, canal ->
                if (modoSelecao) alternarSelecao(dvr.id, canal) else abrirCanal(dvr, canal)
            },
            aoLongoPressoHeader = { dvr -> confirmarRemover(dvr) },
        )
        recycler.adapter = adapter
        recycler.requestFocus()
        atualizarBotaoMosaico()
    }

    private fun confirmarRemover(dvr: DvrLocal) {
        AlertDialog.Builder(this)
            .setTitle("Remover ${dvr.nome}?")
            .setMessage("Isso só remove do aparelho -- não afeta o DVR em si.")
            .setPositiveButton("Remover") { _, _ ->
                DvrStore.remover(this, dvr.id)
                selecionados.removeAll { it.first == dvr.id }
                carregar()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun alternarSelecao(dvrId: String, canal: Int) {
        val par = dvrId to canal
        if (selecionados.contains(par)) {
            selecionados.remove(par)
        } else {
            if (selecionados.size >= LicencaStore.getMaxCanais(this)) return
            selecionados.add(par)
        }
        adapter.notifyDataSetChanged()
        atualizarBotaoMosaico()
    }

    private fun atualizarBotaoMosaico() {
        btnVerMosaico.visibility = if (selecionados.isNotEmpty()) Button.VISIBLE else Button.GONE
        btnVerMosaico.text = "Ver mosaico (${selecionados.size})"
    }

    private fun abrirCanal(dvr: DvrLocal, canal: Int) {
        val intent = Intent(this, PlaybackActivity::class.java)
        intent.putExtra("urlRtsp", dvr.urlRtsp(canal))
        intent.putExtra("titulo", "${dvr.nome} — Canal $canal")
        startActivity(intent)
    }

    private fun abrirMosaico() {
        if (selecionados.isEmpty()) return
        val urls = selecionados.map { (dvrId, canal) ->
            val dvr = dvrs.first { it.id == dvrId }
            dvr.urlRtsp(canal) to "${dvr.nome} · Canal $canal"
        }
        val intent = Intent(this, MosaicPlaybackActivity::class.java)
        intent.putExtra("urls", urls.map { it.first }.toTypedArray())
        intent.putExtra("rotulos", urls.map { it.second }.toTypedArray())
        startActivity(intent)
    }
}

private class ListaAdapter(
    private val itens: List<ItemLista>,
    private val selecionados: Set<Pair<String, Int>>,
    private val emModoSelecao: () -> Boolean,
    private val aoClicar: (DvrLocal, Int) -> Unit,
    private val aoLongoPressoHeader: (DvrLocal) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TIPO_CABECALHO = 0
        private const val TIPO_CANAL = 1
    }

    override fun getItemViewType(position: Int): Int =
        if (itens[position] is ItemLista.Cabecalho) TIPO_CABECALHO else TIPO_CANAL

    override fun getItemCount(): Int = itens.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TIPO_CABECALHO) {
            CabecalhoViewHolder(inflater.inflate(R.layout.item_header, parent, false))
        } else {
            CanalViewHolder(inflater.inflate(R.layout.item_channel, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = itens[position]) {
            is ItemLista.Cabecalho -> (holder as CabecalhoViewHolder).bind(item.dvr, aoLongoPressoHeader)
            is ItemLista.CanalItem -> (holder as CanalViewHolder).bind(
                item, selecionados.contains(item.dvr.id to item.canal), emModoSelecao(), aoClicar,
            )
        }
    }

    private class CabecalhoViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        fun bind(dvr: DvrLocal, aoLongoPresso: (DvrLocal) -> Unit) {
            itemView.findViewById<TextView>(R.id.textCabecalho).text = "${dvr.nome} (${dvr.host})"
            itemView.setOnLongClickListener { aoLongoPresso(dvr); true }
        }
    }

    private class CanalViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        fun bind(item: ItemLista.CanalItem, selecionado: Boolean, modoSelecao: Boolean, aoClicar: (DvrLocal, Int) -> Unit) {
            val textView = itemView.findViewById<TextView>(R.id.textCanalNome)
            val marca = if (modoSelecao) (if (selecionado) "☑ " else "☐ ") else ""
            textView.text = "$marca Canal ${item.canal}"
            itemView.setOnClickListener { aoClicar(item.dvr, item.canal) }
        }
    }
}
