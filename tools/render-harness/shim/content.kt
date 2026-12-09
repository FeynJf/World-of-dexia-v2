package android.content

class DisplayMetrics { var density = 2.75f }
class Resources { val displayMetrics = DisplayMetrics() }
open class Context { val resources = Resources() }
interface SharedPreferences {
    fun getBoolean(k: String, d: Boolean): Boolean; fun getInt(k: String, d: Int): Int; fun edit(): Editor
    interface Editor { fun putBoolean(k: String, v: Boolean): Editor; fun putInt(k: String, v: Int): Editor; fun apply() }
}
