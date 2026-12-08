package app.mediacentaur.tv.bridge

import app.mediacentaur.tv.player.Mpv

/** An [Mpv] that records what it is asked and answers from what a test put in it. */
class FakeMpv : Mpv {
    val commands = mutableListOf<List<String>>()
    val observed = mutableListOf<Pair<String, Int>>()
    private val held = mutableSetOf<String>()
    val set = mutableListOf<Pair<String, Any>>()
    val strings = mutableMapOf<String, String>()
    val doubles = mutableMapOf<String, Double>()
    var stops = 0
    override var listener: Mpv.Listener? = null
    override fun command(args: List<String>) { commands += args }
    override fun getString(name: String) = strings[name]
    override fun getDouble(name: String) = doubles[name]
    override fun getLong(name: String): Long? = null
    override fun getBoolean(name: String): Boolean? = null
    override fun setString(name: String, value: String) { set += name to value }
    override fun setBoolean(name: String, value: Boolean) { set += name to value }
    override fun setLong(name: String, value: Long) { set += name to value }
    override fun setDouble(name: String, value: Double) { set += name to value }
    override fun observe(name: String, format: Int): Boolean {
        if (!held.add(name)) return false
        observed += name to format
        return true
    }
    override fun stop() { stops++ }
}
