package com.example.froddom.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.froddom.engine.Haptic
import com.example.froddom.engine.SoundCue
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * Session 32: Android's sound: each cue is synthesized on a background thread, written as a 16-bit WAV to the cache directory
 * (SoundPool only loads files) and played through a low-latency [SoundPool]. Haptics go straight to the vibrator.
 */
actual class PlatformSoundOutput(context: Context) : SoundOutput {
  private val pool = SoundPool.Builder().setMaxStreams(STREAMS).setAudioAttributes(
    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
  ).build()
  private val ids = ConcurrentHashMap<SoundCue, Int>()
  private val ready = ConcurrentHashMap.newKeySet<Int>()
  private val streams = ArrayDeque<Int>()
  @Volatile private var released = false

  private val vibrator: Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
  }.getOrNull()?.takeIf { it.hasVibrator() }

  init {
    pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready += id }
    val dir = File(context.cacheDir, "sfx")
    thread(name = "froddom-sfx", isDaemon = true) {
      runCatching {
        dir.mkdirs()
        for (cue in SoundCue.entries) {
          if (released) return@runCatching
          val file = File(dir, "${cue.name.lowercase()}.wav")
          file.writeBytes(wav(SfxSynth.render(cue)))
          ids[cue] = pool.load(file.path, 1)
        }
      }
    }
  }

  override fun play(cue: SoundCue, volume: Float, rate: Float) {
    val id = ids[cue]?.takeIf { it in ready } ?: return
    val stream = pool.play(id, volume, volume, cue.ordinal, 0, rate)
    if (stream == 0) return
    streams.addLast(stream)
    if (streams.size > STREAMS) streams.removeFirst()
  }

  override fun buzz(haptic: Haptic) {
    runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(haptic.millis, if (vibrator.hasAmplitudeControl()) haptic.amplitude else VibrationEffect.DEFAULT_AMPLITUDE)) }
  }

  override fun silence() {
    streams.forEach(pool::stop)
    streams.clear()
    runCatching { vibrator?.cancel() }
  }

  override fun release() {
    released = true
    pool.release()
  }

  private companion object {
    const val STREAMS = 10

    /** [samples] as a mono 16-bit PCM WAV file. */
    fun wav(samples: FloatArray): ByteArray {
      val data = samples.size * 2
      val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
      b.put("RIFF".encodeToByteArray()).putInt(36 + data).put("WAVEfmt ".encodeToByteArray())
      b.putInt(16).putShort(1).putShort(1).putInt(SfxSynth.RATE).putInt(SfxSynth.RATE * 2).putShort(2).putShort(16)
      b.put("data".encodeToByteArray()).putInt(data)
      for (s in samples) b.putShort((s.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
      return b.array()
    }
  }
}
