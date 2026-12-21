package com.oboi.anime.util

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit

data class DlnaDevice(
    val name: String,
    val model: String,
    val controlUrl: String,
    val location: String,
    val udn: String,
)

/** 轻量 DLNA/UPnP 投屏：SSDP 发现 MediaRenderer，AVTransport 推送播放地址 */
object DlnaCaster {
    private const val SSDP_ADDR = "239.255.255.250"
    private const val SSDP_PORT = 1900

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
    }
    private val xmlType = "text/xml; charset=utf-8".toMediaType()

    suspend fun discover(context: Context, timeoutMs: Long = 3500): List<DlnaDevice> =
        withContext(Dispatchers.IO) {
            var lock: WifiManager.MulticastLock? = null
            try {
                val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                lock = wifi?.createMulticastLock("oboi-dlna")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            } catch (_: Exception) {
            }
            try {
                val locations = LinkedHashSet<String>()
                var socket: DatagramSocket? = null
                try {
                    socket = DatagramSocket()
                    socket.soTimeout = 500
                    val message = buildString {
                        append("M-SEARCH * HTTP/1.1\r\n")
                        append("HOST: $SSDP_ADDR:$SSDP_PORT\r\n")
                        append("MAN: \"ssdp:discover\"\r\n")
                        append("MX: 2\r\n")
                        append("ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n")
                    }.toByteArray(Charsets.UTF_8)
                    val target = InetAddress.getByName(SSDP_ADDR)
                    val deadline = System.currentTimeMillis() + timeoutMs
                    var lastSend = 0L
                    val buffer = ByteArray(4096)
                    while (System.currentTimeMillis() < deadline) {
                        val now = System.currentTimeMillis()
                        if (now - lastSend > 900) {
                            runCatching { socket.send(DatagramPacket(message, message.size, target, SSDP_PORT)) }
                            lastSend = now
                        }
                        try {
                            val packet = DatagramPacket(buffer, buffer.size)
                            socket.receive(packet)
                            val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                            val location = parseHeaders(text)["location"]
                            if (!location.isNullOrBlank() && location.startsWith("http")) {
                                locations.add(location)
                            }
                        } catch (_: java.net.SocketTimeoutException) {
                        } catch (_: Exception) {
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    runCatching { socket?.close() }
                }

                val devices = mutableListOf<DlnaDevice>()
                for (location in locations) {
                    val device = runCatching { fetchDevice(location) }.getOrNull() ?: continue
                    if (devices.none { it.udn.isNotBlank() && it.udn == device.udn }) {
                        devices.add(device)
                    }
                }
                devices
            } finally {
                runCatching { lock?.release() }
            }
        }

    private fun parseHeaders(text: String): Map<String, String> {
        val map = HashMap<String, String>()
        text.lines().drop(1).forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                map[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
            }
        }
        return map
    }

    private fun fetchDevice(location: String): DlnaDevice? {
        val request = Request.Builder()
            .url(location)
            .header("User-Agent", "Oboi/1.0.0 (Android)")
            .build()
        val xml = client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string() ?: return null
        }
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        var friendlyName = ""
        var modelName = ""
        var udn = ""
        var urlBase = ""
        var inService = false
        var serviceType = ""
        var controlUrl = ""
        var avControlUrl = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "service" -> {
                            inService = true
                            serviceType = ""
                            controlUrl = ""
                        }
                        "friendlyName" -> if (friendlyName.isBlank()) friendlyName = parser.nextText().trim()
                        "modelName" -> if (modelName.isBlank()) modelName = parser.nextText().trim()
                        "UDN" -> if (udn.isBlank()) udn = parser.nextText().trim()
                        "URLBase" -> if (urlBase.isBlank()) urlBase = parser.nextText().trim()
                        "serviceType" -> if (inService) serviceType = parser.nextText().trim()
                        "controlURL" -> if (inService) controlUrl = parser.nextText().trim()
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.substringAfter(':') == "service") {
                        inService = false
                        if (serviceType.contains("AVTransport") && controlUrl.isNotBlank()) {
                            avControlUrl = controlUrl
                        }
                    }
                }
            }
            event = parser.next()
        }
        if (avControlUrl.isBlank()) return null
        val base = urlBase.ifBlank { location }
        val control = runCatching { URI(base).resolve(avControlUrl).toString() }.getOrDefault(avControlUrl)
        return DlnaDevice(
            name = friendlyName.ifBlank { "DLNA 设备" },
            model = modelName,
            controlUrl = control,
            location = location,
            udn = udn,
        )
    }

    private fun soap(device: DlnaDevice, action: String, bodyXml: String): Result<Unit> {
        val envelope = "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
            "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
            "<s:Body><u:$action xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">$bodyXml</u:$action></s:Body></s:Envelope>"
        return runCatching {
            val request = Request.Builder()
                .url(device.controlUrl)
                .header("Content-Type", "text/xml; charset=utf-8")
                .header("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#$action\"")
                .header("User-Agent", "Oboi/1.0.0 (Android)")
                .post(envelope.toRequestBody(xmlType))
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty()
                    throw IllegalStateException("HTTP ${resp.code} ${err.take(100)}")
                }
            }
        }
    }

    suspend fun cast(device: DlnaDevice, url: String, title: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val meta = "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" " +
                "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" " +
                "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">" +
                "<item id=\"0\" parentID=\"-1\" restricted=\"1\">" +
                "<dc:title>${escapeXml(title)}</dc:title>" +
                "<upnp:class>object.item.videoItem</upnp:class>" +
                "<res protocolInfo=\"http-get:*:video/*:*\">${escapeXml(url)}</res>" +
                "</item></DIDL-Lite>"
            val set = soap(
                device,
                "SetAVTransportURI",
                "<InstanceID>0</InstanceID><CurrentURI>${escapeXml(url)}</CurrentURI>" +
                    "<CurrentURIMetaData>${escapeXml(meta)}</CurrentURIMetaData>",
            )
            if (set.isFailure) return@withContext set
            soap(device, "Play", "<InstanceID>0</InstanceID><Speed>1</Speed>")
        }

    suspend fun stop(device: DlnaDevice): Result<Unit> = withContext(Dispatchers.IO) {
        soap(device, "Stop", "<InstanceID>0</InstanceID>")
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
