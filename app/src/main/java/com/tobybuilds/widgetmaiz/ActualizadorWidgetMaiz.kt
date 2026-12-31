package com.tobybuilds.widgetmaiz

/**
 * Lo que queda del widget de columnas: solo las ayudas de texto que usan los demas
 * widgets. El widget de columnas se saco de la app; aqui no hay nada que pinte.
 */
object ActualizadorWidgetMaiz {

    // Toby: como mucho dos elementos graficos por fila y el nombre del equipo se
    // tiene que leer. El calendario manda emojis en un campo aparte y ademas dentro
    // del titulo (los colores del equipo); nos quedamos con dos y el texto va limpio.
    private val patronEmoji = Regex(
        "[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{2B00}-\\x{2BFF}" +
            "\\x{1F1E6}-\\x{1F1FF}\\x{FE0F}\\x{200D}\\x{20E3}\\x{E0020}-\\x{E007F}]+"
    )

    private fun unidadesEmoji(texto: String): List<String> {
        if (texto.isEmpty()) return emptyList()
        val limite = java.text.BreakIterator.getCharacterInstance()
        limite.setText(texto)
        val salida = mutableListOf<String>()
        var a = limite.first()
        var b = limite.next()
        while (b != java.text.BreakIterator.DONE) {
            val trozo = texto.substring(a, b)
            if (trozo.isNotBlank() && patronEmoji.matches(trozo)) {
                val codigo = trozo.codePointAt(0)
                val continua = codigo == 0xFE0F || codigo == 0x200D ||
                    codigo in 0xE0020..0xE007F || codigo in 0x1F3FB..0x1F3FF
                if (continua && salida.isNotEmpty()) {
                    salida[salida.size - 1] = salida.last() + trozo
                } else {
                    salida.add(trozo)
                }
            }
            a = b
            b = limite.next()
        }
        return salida
    }

    internal fun quitarEmojis(texto: String): String =
        texto.replace(patronEmoji, " ").replace(Regex("\\s+"), " ").trim()

    internal fun emojiInicial(texto: String): String {
        val encontrado = patronEmoji.find(texto) ?: return ""
        return if (encontrado.range.first == 0) encontrado.value else ""
    }

    internal fun graficosDeFila(evento: EventoWidgetMaiz): String {
        val unidades = unidadesEmoji(evento.emojis) + unidadesEmoji(emojiInicial(evento.titulo))
        return when {
            unidades.isEmpty() -> ""
            unidades.size <= 2 -> unidades.joinToString("")
            else -> unidades.first() + unidades.last()
        }
    }

    internal fun tituloLegible(titulo: String, hayGraficos: Boolean): String {
        var texto = quitarEmojis(titulo)
        // El calendario antepone la categoria ("Futbol · "); con los emojis delante
        // sobra y se come el nombre del equipo.
        if (hayGraficos) {
            texto = texto.replace(Regex("^[^·]{1,16}·\\s*"), "")
        }
        return texto.trim()
    }
}
