package br.com.neuraworks.neuraseg.lite

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.GridLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.PlayerView
import kotlin.math.ceil
import kotlin.math.sqrt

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

            try {
                val mediaSource = RtspMediaSource.Factory()
                    .setForceUseRtpTcp(true)
                    .createMediaSource(MediaItem.fromUri(urls[i]))
                val exoPlayer = ExoPlayer.Builder(this).build()
                exoPlayer.volume = 0f
                players.add(exoPlayer)
                playerView.player = exoPlayer
                exoPlayer.setMediaSource(mediaSource)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            } catch (e: Exception) {
                textRotulo.text = "${textRotulo.text} (falhou)"
            }
        }
    }

    override fun onDestroy() {
        players.forEach { it.release() }
        players.clear()
        super.onDestroy()
    }
}
