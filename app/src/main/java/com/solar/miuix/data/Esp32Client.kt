package com.solar.miuix.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Esp32Client {
    fun read(baseUrl: String, endpoint: String = "/api/readings"): SolarReading {
        val normalized = baseUrl.trim().removeSuffix("/")
        require(normalized.startsWith("http://") || normalized.startsWith("https://")) {
            "Enter a URL beginning with http:// or https://"
        }
        val path = if (endpoint.startsWith("/")) endpoint else "/$endpoint"
        val connection = (URL(normalized + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("ESP32 returned HTTP $code")
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val voltage = json.number("voltage", "voltage_v", "v")
            val current = json.number("current", "current_a", "a")
            val power = json.numberOrNull("power", "power_w", "w") ?: voltage * current
            val energy = json.numberOrNull("energy_wh", "energy", "wh") ?: 0.0
            require(voltage >= 0 && current >= 0 && power >= 0) { "Sensor values cannot be negative" }
            return SolarReading(voltage, current, power, energy)
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.number(vararg keys: String): Double =
        numberOrNull(*keys) ?: error("JSON is missing ${keys.first()} value")

    private fun JSONObject.numberOrNull(vararg keys: String): Double? {
        for (key in keys) if (has(key) && !isNull(key)) return optDouble(key)
        return null
    }
}
