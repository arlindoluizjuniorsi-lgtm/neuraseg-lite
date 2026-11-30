package br.com.neuraworks.neuraseg.lite

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

class PlaybackActivity : AppCompatActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var textAjuste: TextView

    private val modosImagem = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to "Ajustar à tela",
        AspectRatioFrameLayout.RESIZE_MODE_FILL to "Preencher a tela",
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_playback)
        // Tá vendo câmera ao vivo -- não pode a TV entrar em descanso
        // sozinha achando que ninguém tá "usando" o app.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val urlRtsp = intent.getStringExtra("urlRtsp")
        val titulo = intent.getStringExtra("titulo") ?: ""

        playerView = findViewById(R.id.playerView)
        playerView.isFocusable = false
        playerView.isFocusableInTouchMode = false
        textAjuste = findViewById(R.id.textAjuste)
        val textMsg = findViewById<TextView>(R.id.textMsg)
        textMsg.text = "Conectando a $titulo..."

        playerView.resizeMode = Prefs.getResizeMode(this)
        aplicarBrilhoSalvo()

        if (urlRtsp == null) {
            textMsg.text = "Dados inválidos pra abrir esse canal."
            return
        }
        iniciarPlayer(textMsg, urlRtsp)
    }

    private fun iniciarPlayer(textMsg: TextView, urlRtsp: String) {
        val mediaSource = RtspMediaSource.Factory()
            .setForceUseRtpTcp(true) // TCP é mais confiável que UDP pra RTSP atrás de NAT/roteador comum
            .createMediaSource(MediaItem.fromUri(urlRtsp))

        val exoPlayer = ExoPlayer.Builder(this).build().also { player = it }
        playerView.player = exoPlayer

        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> textMsg.visibility = TextView.GONE
                    Player.STATE_BUFFERING -> textMsg.visibility = TextView.VISIBLE
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                textMsg.text = "Erro no stream:\n${descreverErro(error)}"
                textMsg.visibility = TextView.VISIBLE
            }
        })

        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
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

    private fun alternarModoImagem() {
        val atual = playerView.resizeMode
        val indiceAtual = modosImagem.indexOfFirst { it.first == atual }
        val proximo = modosImagem[(indiceAtual + 1) % modosImagem.size]
        playerView.resizeMode = proximo.first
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
        player?.release()
        player = null
        super.onDestroy()
    }
}
