package com.tobybuilds.widgetmaiz

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore

/** Constantes y ajustes del widget que gira. */
object ConstantesGira {
    const val ACCION_SIGUIENTE = "com.tobybuilds.widgetmaiz.GIRA_SIGUIENTE"
    const val ACCION_ALARMA = "com.tobybuilds.widgetmaiz.GIRA_ALARMA"
    const val ACCION_ABRIR_AJUSTES = "com.tobybuilds.widgetmaiz.GIRA_AJUSTES"

    const val CLAVE_MODO = "gira_modo"
    const val CLAVE_CARA = "gira_cara"
    const val CLAVE_ALBUMES = "gira_albumes"
    const val CLAVE_VISTAS = "gira_vistas"

    const val MODO_DESBLOQUEO = "desbloqueo"
    const val MODO_HORA = "hora"
    const val MODO_TOQUE = "toque"

    const val CARA_AGENDA = 0
    const val CARA_FOTO = 1
    const val CARA_VERSICULO = 2
    const val CARA_PARTIDO = 3
    const val TOTAL_CARAS = 4

    const val HORA_DEL_VERSICULO = 21
    const val MINUTOS_ALARMA = 60
}

class PreferenciasGira(contexto: Context) {
    private val preferencias = contexto.getSharedPreferences(
        ConstantesWidgetMaiz.PREFS_NOMBRE,
        Context.MODE_PRIVATE
    )

    var modo: String
        get() = preferencias.getString(ConstantesGira.CLAVE_MODO, ConstantesGira.MODO_DESBLOQUEO)
            ?: ConstantesGira.MODO_DESBLOQUEO
        set(valor) {
            preferencias.edit().putString(ConstantesGira.CLAVE_MODO, valor).apply()
        }

    var cara: Int
        get() = preferencias.getInt(ConstantesGira.CLAVE_CARA, ConstantesGira.CARA_AGENDA)
        set(valor) {
            preferencias.edit().putInt(ConstantesGira.CLAVE_CARA, valor).apply()
        }

    var albumes: Set<String>
        get() = preferencias.getStringSet(ConstantesGira.CLAVE_ALBUMES, emptySet()) ?: emptySet()
        set(valor) {
            // Si cambian los albumes, se olvida lo ya visto para empezar de nuevo.
            preferencias.edit()
                .putStringSet(ConstantesGira.CLAVE_ALBUMES, valor)
                .putStringSet(ConstantesGira.CLAVE_VISTAS, emptySet())
                .apply()
        }

    var vistas: MutableSet<String>
        get() = HashSet(preferencias.getStringSet(ConstantesGira.CLAVE_VISTAS, emptySet()) ?: emptySet())
        set(valor) {
            preferencias.edit().putStringSet(ConstantesGira.CLAVE_VISTAS, valor).apply()
        }

    fun marcarVista(id: String) {
        val actual = vistas
        actual.add(id)
        vistas = actual
    }

    fun olvidarVistas() {
        vistas = HashSet()
    }
}

/** Las fotos de los albumes que él escoja, sin repetir hasta agotarlas. */
object FotosAlbum {

    data class Album(val id: String, val nombre: String, val cuantas: Int)

    data class Foto(val id: String, val uri: Uri)

    fun albumes(contexto: Context): List<Album> {
        val lista = mutableListOf<Album>()
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val proyeccion = arrayOf(
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media._ID
        )
        try {
            contexto.contentResolver.query(uri, proyeccion, null, null, null)?.use { c ->
                val idxId = c.getColumnIndex(MediaStore.Images.Media.BUCKET_ID)
                val idxNombre = c.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val cuenta = HashMap<String, Int>()
                val nombres = HashMap<String, String>()
                while (c.moveToNext()) {
                    if (idxId < 0) break
                    val id = c.getString(idxId) ?: continue
                    cuenta[id] = (cuenta[id] ?: 0) + 1
                    if (!nombres.containsKey(id)) {
                        nombres[id] = if (idxNombre >= 0) c.getString(idxNombre) ?: id else id
                    }
                }
                cuenta.forEach { (id, n) ->
                    lista.add(Album(id, nombres[id] ?: id, n))
                }
            }
        } catch (_: Throwable) {
        }
        return lista.sortedByDescending { it.cuantas }
    }

    /**
     * La siguiente foto de esos albumes que no haya salido todavia. Si ya salieron
     * todas, se empieza otra vez por la primera.
     */
    fun siguiente(contexto: Context, albumes: Set<String>, vistas: Set<String>): Foto? {
        if (albumes.isEmpty()) return null
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val proyeccion = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.BUCKET_ID
        )
        val seleccion = albumes.joinToString(" OR ") { MediaStore.Images.Media.BUCKET_ID + "=?" }
        val argumentos = albumes.toTypedArray()
        val candidatas = mutableListOf<Foto>()
        try {
            contexto.contentResolver.query(
                uri, proyeccion, seleccion, argumentos,
                MediaStore.Images.Media.DATE_ADDED + " DESC"
            )?.use { c ->
                val idxId = c.getColumnIndex(MediaStore.Images.Media._ID)
                while (c.moveToNext() && candidatas.size < 800) {
                    val id = if (idxId >= 0) c.getLong(idxId) else continue
                    candidatas.add(
                        Foto(
                            id.toString(),
                            Uri.withAppendedPath(
                                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                id.toString()
                            )
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            return null
        }
        if (candidatas.isEmpty()) return null
        val nueva = candidatas.firstOrNull { it.id !in vistas }
        return nueva ?: candidatas.first()
    }

    /** Una copia manejable de la foto, que es lo que se le puede pasar al lanzador. */
    fun miniatura(contexto: Context, foto: Foto, ancho: Int, alto: Int): Bitmap? {
        return try {
            val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contexto.contentResolver.openInputStream(foto.uri)?.use {
                BitmapFactory.decodeStream(it, null, opciones)
            }
            var escala = 1
            while (opciones.outWidth / (escala * 2) >= ancho && opciones.outHeight / (escala * 2) >= alto) {
                escala *= 2
            }
            val leer = BitmapFactory.Options().apply { inSampleSize = escala }
            contexto.contentResolver.openInputStream(foto.uri)?.use {
                BitmapFactory.decodeStream(it, null, leer)
            }
        } catch (_: Throwable) {
            null
        }
    }
}
