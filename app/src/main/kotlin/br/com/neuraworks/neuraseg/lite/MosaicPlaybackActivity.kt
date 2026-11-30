package br.com.neuraworks.neuraseg.lite

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.GridLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Intervalo entre o início de cada player -- abrir vários streams ao
 * mesmo tempo (conexão RTSP + decodificador de vídeo) de uma só vez
 * pode sobrecarregar aparelhos fracos (Fire TV Stick e afins) a ponto
 * de travar/reiniciar o aparelho inteiro, não só o app. */
private const val INTERVALO_ENTRE_PLAYERS_MS = 700L

class MosaicPlaybackActivity : AppCompatActivity() {

    private val players = mutableListOf<ExoPlayer>()
    private val playerViews = mutableListOf<PlayerView>()
    private lateinit var textAjuste: TextView

    private val modosImagem = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom (preenche igual em todas)",
        AspectRatioFrameLayout.RESIZE_MODE_FIT to "Ajustar à tela",
        AspectRatioFrameLayout.RESIZE_MODE_FILL to "Preencher a tela",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mosaic)
        // Tá vendo câmeras ao vivo -- não pode a TV entrar em descanso
        // sozinha achando que ninguém tá "usando" o app.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        textAjuste = findViewById(R.id.textAjuste)

        val urls = intent.getStringArrayExtra("urls")
        val rotulos = intent.getStringArrayExtra("rotulos")
        if (urls == null || urls.isEmpty()) {
            finish()
            return
        }

        val grid = findViewById<GridLayout>(R.id.grid)
        val n = urls.size
        val colunas = ceil(sqrt(n.toDouble())).toInt().coerceAtLeast(1)
        val linhas = ceil(n.toDouble() / colunas).toInt().coerceAtLeast(1)
        grid.columnCount = colunas
        grid.rowCount = linhas

        val resizeModeSalvo = Prefs.getResizeMode(this)
        aplicarBrilhoSalvo()

        val inflater = LayoutInflater.from(this)
        val celulas = mutableListOf<Pair<PlayerView, TextView>>()

        for (i in 0 until n) {
            val celula = inflater.inflate(R.layout.item_mosaic_cell, grid, false)
            val params = GridLayout.LayoutParams(
                GridLayout.spec(i / colunas, 1f),
                GridLayout.spec(i % colunas, 1f),
            )
            params.width = 0
            params.height = 0
            celula.layoutParams = params
            grid.addView(celula)

            val playerView = celula.findViewById<PlayerView>(R.id.playerView)
            playerView.resizeMode = resizeModeSalvo
            playerViews.add(playerView)
            val textRotulo = celula.findViewById<TextView>(R.id.textRotulo)
            textRotulo.text = rotulos?.getOrNull(i) ?: "Canal ${i + 1}"
            celulas.add(playerView to textRotulo)
        }

        // Monta a grade toda de uma vez (é só layout, barato), mas liga
        // os players um de cada vez, com um respiro entre eles.
        lifecycleScope.launch {
            for (i in 0 until n) {
                val (playerView, textRotulo) = celulas[i]
                try {
                    // Voltou a forçar TCP (testado: sem isso, o DVR do
                    // usuário nem conecta -- UDP não funciona nesse ambiente).
                    // O problema do mosaico não era o transporte, então fica
                    // igual o player de 1 canal, que já funcionava.
                    val mediaSource = RtspMediaSource.Factory()
                        .setForceUseRtpTcp(true)
                        .createMediaSource(MediaItem.fromUri(urls[i]))
                    val exoPlayer = ExoPlayer.Builder(this@MosaicPlaybackActivity).build()
                    exoPlayer.volume = 0f
                    exoPlayer.addListener(object : Player.Listener {
                        override fun onPlayerError(error: PlaybackException) {
                            textRotulo.text = "${rotulos?.getOrNull(i) ?: "Canal ${i + 1}"}\n${descreverErro(error)}"
                        }
                    })
                    players.add(exoPlayer)
                    playerView.player = exoPlayer
                    exoPlayer.setMediaSource(mediaSource)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                } catch (e: Exception) {
                    textRotulo.text = "${textRotulo.text} (falhou)"
                }
                if (i < n - 1) delay(INTERVALO_ENTRE_PLAYERS_MS)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { alternarModoImagem(); return true }
                KeyEvent.KEYCODE_DPAD_UP -> { ajustarBrilho(+0.1f); return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { ajustarBrilho(-0.1f); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    // Ajuste de imagem e brilho valem pro mosaico inteiro de uma vez (não
    // dá pra ajustar célula por célula com um controle remoto comum).
    private fun alternarModoImagem() {
        if (playerViews.isEmpty()) return
        val atual = playerViews.first().resizeMode
        val indiceAtual = modosImagem.indexOfFirst { it.first == atual }
        val proximo = modosImagem[(indiceAtual + 1) % modosImagem.size]
        playerViews.forEach { it.resizeMode = proximo.first }
        Prefs.setResizeMode(this, proximo.first)
        mostrarAjuste(proximo.second)
    }

    private fun aplicarBrilhoSalvo() {
        val salvo = Prefs.getBrilho(this)
        if (salvo >= 0f) {
            val params = window.attributes
            params.screenBrightness = salvo
            window.attributes = params
        }
    }

    private fun ajustarBrilho(delta: Float) {
        val atual = window.attributes.screenBrightness.let { if (it < 0f) 0.5f else it }
        val novo = (atual + delta).coerceIn(0.1f, 1.0f)
        val params = window.attributes
        params.screenBrightness = novo
        window.attributes = params
        Prefs.setBrilho(this, novo)
        mostrarAjuste("Brilho: ${(novo * 100).toInt()}%")
    }

    private fun mostrarAjuste(texto: String) {
        textAjuste.text = texto
        textAjuste.visibility = TextView.VISIBLE
        textAjuste.removeCallbacks(ocultarAjuste)
        textAjuste.postDelayed(ocultarAjuste, 2000)
    }

    private val ocultarAjuste = Runnable { textAjuste.visibility = TextView.GONE }

    override fun onDestroy() {
        players.forEach { it.release() }
        players.clear()
        super.onDestroy()
    }
}
