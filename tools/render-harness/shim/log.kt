package android.util
object Log { @JvmStatic fun e(t: String, m: String, e: Throwable): Int { System.err.println("$t: $m $e"); return 0 } }
