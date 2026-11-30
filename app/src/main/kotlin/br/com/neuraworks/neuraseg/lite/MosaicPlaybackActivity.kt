package br.com.neuraworks.neuraseg.lite

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.GridLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mosaic)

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

    override fun onDestroy() {
        players.forEach { it.release() }
        players.clear()
        super.onDestroy()
    }
}
