package app.kronosera.scarecrow.transfer

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import app.kronosera.scarecrow.App
import app.kronosera.scarecrow.util.CELLULAR_DOWNLOAD
import app.kronosera.scarecrow.util.PreferenceUtil.getBoolean
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal object TransferNetwork {
    private val manager get() = App.connectivityManager
    fun permitted(wifiOnly: Boolean = false): Network? {
        val network = manager.activeNetwork ?: return null
        val caps = manager.getNetworkCapabilities(network) ?: return null
        return network.takeIf { caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            ((!wifiOnly && CELLULAR_DOWNLOAD.getBoolean()) || caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) }
    }
    fun available(wifiOnly: Boolean = false) = permitted(wifiOnly) != null
    @androidx.annotation.Keep
    @androidx.annotation.VisibleForTesting
    internal var fixtureConnection: ((URL) -> HttpURLConnection?)? = null
    fun open(url: URL): HttpURLConnection {
        val network = permitted() ?: throw IOException("Waiting for connection")
        return fixtureConnection?.invoke(url) ?: network.openConnection(url) as HttpURLConnection
    }
    fun watch(change: () -> Unit) {
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = change()
            override fun onLost(network: Network) = change()
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = change()
        })
    }
}
