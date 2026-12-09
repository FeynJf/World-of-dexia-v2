package android.media
object AudioManager { const val STREAM_MUSIC = 3 }
object AudioFormat { const val CHANNEL_OUT_MONO = 4; const val ENCODING_PCM_16BIT = 2 }
class AudioTrack(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int) { companion object { const val MODE_STATIC = 0 }
    fun write(d: ShortArray, o: Int, n: Int): Int = n; fun stop() {}; fun reloadStaticData(): Int = 0; fun play() {}; fun release() {} }
