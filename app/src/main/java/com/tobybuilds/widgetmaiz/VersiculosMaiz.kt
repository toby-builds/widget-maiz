package com.tobybuilds.widgetmaiz

import android.content.Context
import android.util.Log
import java.time.LocalDate
import java.util.zip.GZIPInputStream

/**
 * El versiculo del dia, sin internet: la Biblia va dentro del APK.
 *
 * Los dos archivos los deja herramientas/preparar_biblia.py en app/src/main/assets,
 * a partir de la Reina Valera 1909 de eBible.org (dominio publico).
 *
 * - "versiculos_escogidos.txt": la lista de la que se escoge el del dia, escogida a
 *   mano (180 versiculos, 2 de enero de 2027).
 * - "versiculos_del_dia.txt": la lista automatica de antes, ya no se usa.
 * - "biblia_rv1909.txt.gz": la Biblia entera, por si algun dia se quiere que el del
 *   dia salga de todos los versiculos. Para eso se cambia ARCHIVO_EN_USO por
 *   ARCHIVO_COMPLETO y no hay que tocar nada mas.
 *
 * El del dia es el mismo durante todo el dia aunque el widget se redibuje, y no se
 * repite hasta agotar la lista: el indice avanza con un paso coprimo con el total,
 * asi que recorre la lista entera antes de volver al principio.
 */
object VersiculosMaiz {

    private const val ETIQUETA = "WidgetMaizVersiculo"
    private const val ARCHIVO_DIA = "versiculos_escogidos.txt"
    private const val ARCHIVO_COMPLETO = "biblia_rv1909.txt.gz"

    // Para alternar toda la Biblia (opcion a), pon aqui ARCHIVO_COMPLETO.
    private const val ARCHIVO_EN_USO = ARCHIVO_DIA

    private const val PASO_BASE = 7919L
    private const val SALTO_BASE = 13L
    const val VERSION = "REINA VALERA 1909"

    data class Versiculo(val referencia: String, val texto: String)

    @Volatile
    private var cache: List<Versiculo>? = null

    private fun cargar(contexto: Context): List<Versiculo> {
        cache?.let { return it }
        val lista = mutableListOf<Versiculo>()
        try {
            // aapt guarda el .gz con otro nombre y ya descomprimido, asi que se prueban
            // los dos nombres y se mira la cabecera para saber si viene comprimido.
            val crudo = abrirAsset(contexto, ARCHIVO_EN_USO)
            val entrada = if (vieneComprimido(crudo)) GZIPInputStream(crudo) else crudo
            entrada.bufferedReader(Charsets.UTF_8).useLines { lineas ->
                lineas.forEach { linea ->
                    val corte = linea.indexOf('|')
                    if (corte > 0) {
                        val referencia = linea.substring(0, corte).trim()
                        val texto = linea.substring(corte + 1).trim()
                        if (referencia.isNotEmpty() && texto.isNotEmpty()) {
                            lista.add(Versiculo(referencia, texto))
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(ETIQUETA, "No pude leer " + ARCHIVO_EN_USO, t)
        }
        Log.i(ETIQUETA, "versiculos cargados: " + lista.size + " de " + ARCHIVO_EN_USO)
        cache = lista
        return lista
    }

    private fun abrirAsset(contexto: Context, nombre: String): java.io.InputStream {
        return try {
            contexto.assets.open(nombre)
        } catch (t: Throwable) {
            val sinGz = nombre.removeSuffix(".gz")
            contexto.assets.open(sinGz)
        }
    }

    private fun vieneComprimido(entrada: java.io.InputStream): Boolean {
        entrada.mark(2)
        val primero = entrada.read()
        val segundo = entrada.read()
        entrada.reset()
        return primero == 0x1f && segundo == 0x8b
    }

    private fun mcd(a: Long, b: Long): Long = if (b == 0L) a else mcd(b, a % b)

    private fun pasoCoprimo(total: Int): Long {
        var paso = PASO_BASE
        while (mcd(paso, total.toLong()) != 1L) paso += 1L
        return paso
    }

    fun delDia(contexto: Context): Versiculo? {
        val lista = cargar(contexto)
        if (lista.isEmpty()) return null
        val dia = LocalDate.now().toEpochDay()
        val total = lista.size.toLong()
        val indice = Math.floorMod(dia * pasoCoprimo(lista.size) + SALTO_BASE, total).toInt()
        return lista[indice]
    }

    fun referenciaBonita(referencia: String): String {
        // "PSA 90:12" -> "SALMO 90:12"
        val partes = referencia.split(" ")
        if (partes.size != 2) return referencia
        val libro = NOMBRES[partes[0]] ?: partes[0]
        return libro + " " + partes[1]
    }

    private val NOMBRES = mapOf(
        "GEN" to "GÉNESIS", "EXO" to "ÉXODO", "LEV" to "LEVÍTICO", "NUM" to "NÚMEROS",
        "DEU" to "DEUTERONOMIO", "JOS" to "JOSUÉ", "JDG" to "JUECES", "RUT" to "RUT",
        "1SA" to "1 SAMUEL", "2SA" to "2 SAMUEL", "1KI" to "1 REYES", "2KI" to "2 REYES",
        "1CH" to "1 CRÓNICAS", "2CH" to "2 CRÓNICAS", "EZR" to "ESDRAS", "NEH" to "NEHEMÍAS",
        "EST" to "ESTER", "JOB" to "JOB", "PSA" to "SALMO", "PRO" to "PROVERBIOS",
        "ECC" to "ECLESIASTÉS", "SOL" to "CANTARES", "ISA" to "ISAÍAS", "JER" to "JEREMÍAS",
        "LAM" to "LAMENTACIONES", "EZE" to "EZEQUIEL", "DAN" to "DANIEL", "HOS" to "OSEAS",
        "JOE" to "JOEL", "AMO" to "AMÓS", "OBA" to "ABDÍAS", "JON" to "JONÁS",
        "MIC" to "MIQUEAS", "NAH" to "NAHÚM", "HAB" to "HABACUC", "ZEP" to "SOFONÍAS",
        "HAG" to "HAGEO", "ZEC" to "ZACARÍAS", "MAL" to "MALAQUÍAS", "MAT" to "MATEO",
        "MAR" to "MARCOS", "LUK" to "LUCAS", "JOH" to "JUAN", "ACT" to "HECHOS",
        "ROM" to "ROMANOS", "1CO" to "1 CORINTIOS", "2CO" to "2 CORINTIOS", "GAL" to "GÁLATAS",
        "EPH" to "EFESIOS", "PHI" to "FILIPENSES", "COL" to "COLOSENSES", "1TH" to "1 TESALONICENSES",
        "2TH" to "2 TESALONICENSES", "1TI" to "1 TIMOTEO", "2TI" to "2 TIMOTEO", "TIT" to "TITO",
        "PHM" to "FILEMÓN", "HEB" to "HEBREOS", "JAM" to "SANTIAGO", "1PE" to "1 PEDRO",
        "2PE" to "2 PEDRO", "1JO" to "1 JUAN", "2JO" to "2 JUAN", "3JO" to "3 JUAN",
        "JUD" to "JUDAS", "REV" to "APOCALIPSIS"
    )
}
