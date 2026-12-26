package ke.grif.app

import android.app.*
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.*

// Plays the ring itself, so sound does not depend on notification settings.
class RingService : Service() {
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        @Suppress("DEPRECATION")
        val note = intent?.getParcelableExtra<Notification>("note")
        if (intent == null || note == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        quiet()
        startForeground(intent.getIntExtra("id", 1).coerceAtLeast(1), note)
        player = play(ringUri(this)) ?: play(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
        getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 800), 0))
        handler.postDelayed({ stopSelf() }, intent.getIntExtra("ring", 30) * 1000L)
        return START_NOT_STICKY
    }

    private fun play(uri: Uri): MediaPlayer? = runCatching {
        MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build())
            setDataSource(this@RingService, uri)
            isLooping = true
            prepare()
            start()
        }
    }.getOrNull()

    private fun quiet() {
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        getSystemService(Vibrator::class.java).cancel()
    }

    override fun onDestroy() {
        quiet()
        super.onDestroy()
    }
}
