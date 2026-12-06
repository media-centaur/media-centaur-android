package app.mediacentaur.tv.shell

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.WebView
import android.widget.Button
import android.widget.EditText
import app.mediacentaur.tv.BuildConfig
import app.mediacentaur.tv.Log
import app.mediacentaur.tv.R
import app.mediacentaur.tv.bridge.Channel
import app.mediacentaur.tv.bridge.DeviceDeclaration
import app.mediacentaur.tv.player.Player

/**
 * The app's one activity: the host-address screen until an address is
 * known, then the WebView shell over an always-attached player surface.
 * The page stays up during a viewing — it is the TV's OSD — and every
 * remote key goes to it; Back goes to the page as its BACK action, which
 * closes an open menu or stops the viewing through the host. Nothing is
 * sent to mpv from here. Back with nothing left to peel finishes the
 * activity (the shell's `onLeave`). A debug build launched with `--es host <url>`
 * takes the address without typing (`mc-tv launch --host`); a release build
 * ignores it, since the activity is exported and any app could send one.
 *
 * The channel is open only while the activity is in front (`onStop`,
 * `onStart`).
 *
 * The activity owns the device's one channel and one mpv, so it is one
 * instance for as long as the app is in use. `singleTask` hands a second
 * launch (an icon tap after `am start`) to this instance's `onNewIntent`;
 * two instances would hold two channels under one player id, each evicting
 * the other on the host every second. `configChanges` keeps a dark-mode
 * switch, a font size or language change, a window resize, a rotation (Android 16 ignores the fixed
 * orientation on large screens) or a keyboard from recreating it, which
 * would destroy mpv mid-film; the WebView and the surface resize themselves.
 */
class MainActivity : Activity() {
    private lateinit var hostAddress: HostAddress
    private lateinit var shell: Shell
    private lateinit var player: Player
    private lateinit var webView: WebView
    private lateinit var addressScreen: View
    private lateinit var addressField: EditText
    private lateinit var formFactor: DeviceDeclaration.FormFactor
    private var channel: Channel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFormat(android.graphics.PixelFormat.TRANSLUCENT)
        setContentView(R.layout.activity_main)
        formFactor = DeviceDeclaration.formFactor(this)
        requestedOrientation = Orientation.requested(formFactor, viewing = false)
        hideSystemBars()
        // The screen stays on while the app is in front: a phone otherwise
        // sleeps mid-film, and a work profile can cap its timeout. A setting
        // for it can come later.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        webView = findViewById(R.id.web_view)
        addressScreen = findViewById(R.id.address_screen)
        addressField = findViewById(R.id.address_field)
        hostAddress = HostAddress(this)
        player = Player(this, findViewById<SurfaceView>(R.id.player_surface), onViewingChanged = ::onViewingChanged)
        shell = Shell(webView, onPaired = ::onPaired, onLeave = ::finish)
        findViewById<Button>(R.id.address_button).setOnClickListener { submitAddress() }
        addressField.setOnEditorActionListener { _, _, _ -> submitAddress(); true }
        takeHostFrom(intent)
        start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (takeHostFrom(intent)) start()
    }

    private fun takeHostFrom(intent: Intent?): Boolean {
        if (!BuildConfig.DEBUG) return false
        val url = intent?.getStringExtra(EXTRA_HOST)?.let(HostAddress::normalize) ?: return false
        Log.i("host address from intent: $url")
        hostAddress.url = url
        return true
    }

    private fun start() {
        val url = hostAddress.url
        if (url == null) {
            addressScreen.visibility = View.VISIBLE
            webView.visibility = View.GONE
            addressField.requestFocus()
            return
        }
        addressScreen.visibility = View.GONE
        webView.visibility = View.VISIBLE
        channel?.stop()
        channel = null
        shell.load(url)
    }

    private fun submitAddress() {
        val url = HostAddress.normalize(addressField.text.toString()) ?: return
        hostAddress.url = url
        start()
    }

    // A channel belongs to a living activity: one opened after onDestroy
    // would never be stopped. One the host replaced has ended and does not
    // reconnect by itself; a paired page loading here is this activity's
    // reason to hold the player again.
    private fun onPaired() {
        if (isDestroyed) return
        if (channel?.ended != false) openChannel()
    }

    private fun openChannel() {
        val url = hostAddress.url ?: return
        channel = Channel(url, player, DeviceDeclaration.of(this)).also { it.start() }
    }

    // The device is a player only while the app is in front. Out of sight
    // (Home, another app, the screen off) a viewing would play on with no
    // picture until Android froze the process, and the host would go on
    // offering a player that cannot answer: so the viewing pauses and the
    // channel closes, and the host knows at once. Coming back opens a
    // channel again; the host's session reattaches to it, or recovers the
    // paused file from mpv when it has stopped waiting.
    override fun onStop() {
        player.pause()
        channel?.stop()
        super.onStop()
    }

    override fun onStart() {
        super.onStart()
        if (channel?.ended == true) openChannel()
    }

    // A phone's status and navigation bars take the screen from the picture
    // and the page; hidden, a swipe from the edge shows them for a moment.
    // The window also reaches into the camera cutout (the default letterboxes
    // an immersive window away from it, leaving a dead strip): the page
    // knows the cutout through `viewport-fit=cover` and keeps its chrome out
    // of it with the safe-area insets. A TV has none of this, so nothing
    // changes there.
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    // The page stays over the video: it is the TV's OSD (campaign M5). A
    // viewing turns the device to landscape for its life; its end hands the
    // orientation back to the form factor's. Called from the player's
    // thread; the window is the UI thread's.
    private fun onViewingChanged(viewing: Boolean) {
        Log.i(if (viewing) "shell: viewing started, page stays up" else "shell: viewing ended")
        runOnUiThread { requestedOrientation = Orientation.requested(formFactor, viewing) }
    }

    // Back and Menu never reach the WebView as key events, so the shell hands
    // them to the page itself; every other key the WebView delivers as is.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (webView.visibility != View.VISIBLE) return super.dispatchKeyEvent(event)
        val down = event.action == KeyEvent.ACTION_DOWN
        return when (event.keyCode) {
            KeyEvent.KEYCODE_BACK -> { if (down) shell.back(); true }
            KeyEvent.KEYCODE_MENU -> { if (down) shell.menu(); true }
            else -> super.dispatchKeyEvent(event)
        }
    }

    override fun onDestroy() {
        channel?.stop()
        shell.destroy()
        player.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_HOST = "host"
    }
}
