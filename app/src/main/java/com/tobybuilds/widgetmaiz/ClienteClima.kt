package com.tobybuilds.widgetmaiz

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Clima por red, sin GPS y sin cuenta. Open-Meteo no pide clave.
 * Se consulta como mucho una vez por hora (MS_CACHE) y el resultado se guarda
 * en preferencias; si falla la consulta se mantiene el ultimo dato bueno.
 */
object ClienteClima {

    private const val ETIQUETA = "WidgetMaizClima"
    private const val MS_CACHE = 60L * 60L * 1000L

    // Con el pais al lado: hay muchos nombres de ciudad repetidos y asi se sabe
    // de cual de todos se esta hablando.
    data class Ciudad(
        val nombre: String,
        val region: String,
        val pais: String,
        val latitud: Double,
        val longitud: Double
    ) {
        val etiqueta: String
            get() = if (pais.isEmpty()) nombre else "$nombre, $pais"

        val ubicacion: String
            get() = listOf(region, pais).filter { it.isNotEmpty() }.joinToString(", ")
    }

    fun geocodificarVarias(nombre: String, limite: Int = 6): List<Ciudad> {
        val limpio = nombre.trim()
        if (limpio.isEmpty()) return emptyList()
        val url = "https://geocoding-api.open-meteo.com/v1/search?count=" + limite +
            "&language=es&format=json&name=" + URLEncoder.encode(limpio, "UTF-8")
        val json = leer(url) ?: return emptyList()
        return try {
            val resultados = JSONObject(json).optJSONArray("results") ?: return emptyList()
            val salida = mutableListOf<Ciudad>()
            for (i in 0 until resultados.length()) {
                val fila = resultados.getJSONObject(i)
                salida.add(
                    Ciudad(
                        fila.optString("name", limpio),
                        fila.optString("admin1", ""),
                        fila.optString("country", ""),
                        fila.getDouble("latitude"),
                        fila.getDouble("longitude")
                    )
                )
            }
            salida
        } catch (t: Throwable) {
            Log.e(ETIQUETA, "No pude leer la geocodificacion", t)
            emptyList()
        }
    }

    fun geocodificar(nombre: String): Ciudad? = geocodificarVarias(nombre, 1).firstOrNull()

    fun actualizarSiToca(contexto: Context, forzar: Boolean = false): Boolean {
        val preferencias = PreferenciasWidgetMaiz(contexto)
        val latitud = preferencias.climaLatitud
        val longitud = preferencias.climaLongitud
        if (latitud == 0.0 && longitud == 0.0) return false

        val ahora = System.currentTimeMillis()
        if (!forzar && preferencias.climaActualizado > 0L &&
            ahora - preferencias.climaActualizado < MS_CACHE
        ) {
            return true
        }

        val url = "https://api.open-meteo.com/v1/forecast?latitude=" + latitud +
            "&longitude=" + longitud +
            "&current=temperature_2m,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=1"
        val json = leer(url) ?: return false
        return try {
            val raiz = JSONObject(json)
            val actual = raiz.getJSONObject("current")
            val diario = raiz.getJSONObject("daily")
            val temperatura = Math.round(actual.getDouble("temperature_2m"))
            val codigo = actual.optInt("weather_code", -1)
            val maxima = Math.round(diario.getJSONArray("temperature_2m_max").getDouble(0))
            val minima = Math.round(diario.getJSONArray("temperature_2m_min").getDouble(0))
            preferencias.climaTexto = preferencias.climaCiudad + " · " + temperatura + "° " +
                estado(codigo) + " " + maxima + "°/" + minima + "°"
            // por partes, para el mosaico
            preferencias.climaTemperatura = temperatura.toInt()
            preferencias.climaEstado = estado(codigo)
            preferencias.climaMaxima = maxima.toInt()
            preferencias.climaMinima = minima.toInt()
            preferencias.climaEmoji = emoji(codigo)
            preferencias.climaActualizado = ahora
            true
        } catch (t: Throwable) {
            Log.e(ETIQUETA, "No pude leer la respuesta del clima", t)
            false
        }
    }

    private fun emoji(codigo: Int): String = when (codigo) {
        0 -> "☀️"
        1, 2 -> "🌤"
        3 -> "☁️"
        45, 48 -> "🌫"
        in 51..57 -> "🌦"
        in 61..67 -> "🌧"
        in 71..77 -> "❄️"
        in 80..82 -> "🌧"
        in 95..99 -> "⛈"
        else -> "🌡"
    }

    private fun estado(codigo: Int): String = when (codigo) {
        0 -> "Despejado"
        1, 2 -> "Poco nuboso"
        3 -> "Nublado"
        45, 48 -> "Niebla"
        in 51..57 -> "Llovizna"
        in 61..67 -> "Lluvia"
        in 71..77 -> "Nieve"
        in 80..82 -> "Chubascos"
        in 95..99 -> "Tormenta"
        else -> ""
    }

    private fun leer(urlTexto: String): String? {
        var conexion: HttpURLConnection? = null
        return try {
            conexion = (URL(urlTexto).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
            }
            if (conexion.responseCode != 200) {
                Log.w(ETIQUETA, "El clima respondio " + conexion.responseCode)
                null
            } else {
                conexion.inputStream.bufferedReader().use { it.readText() }
            }
        } catch (t: Throwable) {
            Log.e(ETIQUETA, "Fallo la consulta de red", t)
            null
        } finally {
            conexion?.disconnect()
        }
    }
}
