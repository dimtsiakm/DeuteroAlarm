package gr.deftero.alarm

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager

/**
 * Βοηθός για WiFi/Internet.
 * Λειτουργεί επειδή η εφαρμογή έχει targetSdk 28: τα setWifiEnabled / enableNetwork
 * επιτρέπονται ακόμα σε εφαρμογές που στοχεύουν Android 9.
 */
@Suppress("DEPRECATION")
class NetHelper(ctx: Context) {
    private val app = ctx.applicationContext
    private val cm = app.getSystemService(ConnectivityManager::class.java)
    private val wm = app.getSystemService(Context.WIFI_SERVICE) as WifiManager

    fun hasInternet(): Boolean {
        val n = cm.activeNetwork ?: return false
        val c = cm.getNetworkCapabilities(n) ?: return false
        return c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun wifiEnabled(): Boolean = wm.isWifiEnabled

    fun enableWifi(): Boolean {
        return try {
            wm.setWifiEnabled(true)
        } catch (e: Exception) {
            false
        }
    }

    /** Το όνομα του WiFi που είμαστε συνδεδεμένοι (χρειάζεται άδεια & υπηρεσία τοποθεσίας). */
    fun currentSsid(): String? {
        val raw = try {
            wm.connectionInfo?.ssid
        } catch (e: Exception) {
            null
        } ?: return null
        if (raw.isBlank() || raw == "<unknown ssid>" || raw == "0x") return null
        return raw.trim('"')
    }

    /** Ζητά σύνδεση σε συγκεκριμένο αποθηκευμένο δίκτυο. */
    @SuppressLint("MissingPermission")
    fun connectTo(ssid: String): Boolean {
        val target = ssid.trim()
        if (target.isEmpty()) return false
        return try {
            val conf = wm.configuredNetworks
                ?.firstOrNull { it.SSID?.trim('"') == target }
                ?: return false
            val ok = wm.enableNetwork(conf.networkId, true)
            wm.reconnect()
            ok
        } catch (e: Exception) {
            false
        }
    }
}
