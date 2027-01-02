#!/usr/bin/env python3
"""Prepara los versiculos que van dentro del APK, sin depender de internet en el telefono.

Baja la Reina Valera 1909 de eBible.org (dominio publico) y deja dos archivos en
app/src/main/assets:

  biblia_rv1909.txt.gz    la Biblia entera, un versiculo por linea: "PSA 90:12|texto"
  versiculos_del_dia.txt  la lista de la que sale el versiculo del dia

La lista del dia se arma con reglas fijas, asi que siempre sale igual: versiculos de
salmos, proverbios, profetas y cartas que se sostienen solos (sin "Y dijo...", sin
genealogias, sin frases cortadas a la mitad).
"""

import gzip
import io
import os
import re
import sys
import urllib.request
import zipfile

URL = "https://ebible.org/Scriptures/spaRV1909_vpl.zip"
DENTRO = "spaRV1909_vpl.txt"

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(RAIZ, "app", "src", "main", "assets")
# Lista escogida a mano (2 de enero de 2027): una referencia por linea, "PSA 46:1".
# De aqui sale el versiculo del dia; el texto se busca en el mismo corpus.
ESCOGIDOS = os.path.join(RAIZ, "herramientas", "versiculos_escogidos.txt")

# Encabezados y colas que no son el versiculo: se quitan al escribir la lista escogida.
# Son el titulo del salmo, la letra hebrea del 119, la nota musical de Habacuc y el
# marco del dialogo de Zacarias. El texto del versiculo no se toca.
QUITAR = {
    "PSA 23:1": "Salmo de David.",
    "PSA 27:1": "Salmo de David.",
    "PSA 42:1": "Al Músico principal: Masquil á los hijos de Coré.",
    "PSA 46:1": "Al Músico principal: de los hijos de Coré: Salmo sobre Alamoth.",
    "PSA 62:1": "Al Músico principal: á Jeduthún: Salmo de David.",
    "PSA 63:1": "Salmo de David, estando en el desierto de Judá.",
    "PSA 103:1": "Salmo de David.",
    "PSA 133:1": "Cántico gradual: de David.",
    "PSA 119:105": "NUN.",
    "HAB 3:19": "Al jefe de los cantores sobre mis instrumentos de cuerdas.",
    "ZEC 4:6": "Entonces respondió y hablóme, diciendo: Esta es palabra de Jehová á Zorobabel, en que se dice:",
}

LIBROS_DEL_DIA = {
    "PSA", "PRO", "ISA", "MAT", "MAR", "LUK", "JOH", "ROM", "1CO", "2CO", "GAL",
    "EPH", "PHI", "COL", "1TH", "2TI", "HEB", "JAM", "1PE", "1JO", "REV",
}

NO_EMPIEZA = (
    "y ", "e ", "entonces", "dijo", "dijeron", "respondio", "mas ", "porque",
    "pues ", "asi ha dicho", "hablo", "jehova hablo", "he aqui", "id ", "ve ",
    "ven ", "entrad", "tomad", "haced", "no ", "ni ", "sino", "antes ",
)

NO_CONTIENE = ("diciendo", "engendro", "engendrado", "hijo de ", "hermano de ")

PATRON = re.compile(r"^([1-3]?[A-Z]{2,3}) (\d+):(\d+) (.*)$")


def bajar():
    print("bajando " + URL)
    # eBible rechaza al que no se identifica: manda un nombre de agente normal.
    peticion = urllib.request.Request(
        URL,
        headers={
            "User-Agent": "Mozilla/5.0 (X11; Linux x86_64) WidgetMaiz/1.0",
            "Accept": "*/*",
        },
    )
    try:
        with urllib.request.urlopen(peticion, timeout=180) as respuesta:
            datos = respuesta.read()
    except Exception as fallo:
        print("  fallo la descarga directa (%s), pruebo con curl" % fallo)
        import subprocess
        import tempfile
        with tempfile.NamedTemporaryFile(suffix=".zip", delete=False) as temporal:
            ruta = temporal.name
        subprocess.run(["curl", "-sSL", "--max-time", "180", "-A", "WidgetMaiz/1.0", "-o", ruta, URL], check=True)
        with open(ruta, "rb") as archivo:
            datos = archivo.read()
        os.unlink(ruta)
    print("  %d bytes" % len(datos))
    with zipfile.ZipFile(io.BytesIO(datos)) as paquete:
        return paquete.read(DENTRO).decode("utf-8", "replace")


def plano(texto):
    """minusculas sin tildes, para comparar sin pelearse con la ortografia de 1909."""
    reemplazos = {"á": "a", "é": "e", "í": "i", "ó": "o", "ú": "u", "ü": "u"}
    for original, simple in reemplazos.items():
        texto = texto.replace(original, simple)
    return texto.lower()


def main():
    texto = bajar()
    versiculos = []
    for linea in texto.splitlines():
        encontrado = PATRON.match(linea.strip())
        if not encontrado:
            continue
        libro, capitulo, verso, cuerpo = encontrado.groups()
        cuerpo = " ".join(cuerpo.split())
        # los corchetes marcan palabras que el traductor puso de mas: se quedan,
        # pero sin los corchetes, para que se lea corrido.
        cuerpo = cuerpo.replace("[", "").replace("]", "")
        if not cuerpo:
            continue
        versiculos.append((libro, int(capitulo), int(verso), cuerpo))

    print("versiculos leidos: %d" % len(versiculos))
    if len(versiculos) < 30000:
        print("FALLO: faltan versiculos, no preparo nada", file=sys.stderr)
        return 1

    os.makedirs(ASSETS, exist_ok=True)

    completo = "".join(
        "%s %d:%d|%s\n" % (libro, capitulo, verso, cuerpo)
        for libro, capitulo, verso, cuerpo in versiculos
    )
    ruta_completo = os.path.join(ASSETS, "biblia_rv1909.txt.gz")
    with open(ruta_completo, "wb") as salida:
        with gzip.GzipFile(fileobj=salida, mode="wb", mtime=0) as comprimido:
            comprimido.write(completo.encode("utf-8"))
    print("biblia entera: %s (%d bytes)" % (ruta_completo, os.path.getsize(ruta_completo)))

    elegidos = []
    for libro, capitulo, verso, cuerpo in versiculos:
        if libro not in LIBROS_DEL_DIA:
            continue
        if not (55 <= len(cuerpo) <= 140):
            continue
        if cuerpo[-1] not in ".!":
            continue
        simple = plano(cuerpo)
        if simple.startswith(NO_EMPIEZA):
            continue
        if any(fragmento in simple for fragmento in NO_CONTIENE):
            continue
        if cuerpo.count(";") > 1 or cuerpo.count(":") > 1:
            continue
        elegidos.append((libro, capitulo, verso, cuerpo))

    print("versiculos para el dia: %d" % len(elegidos))
    if len(elegidos) < 365:
        print("FALLO: muy pocos versiculos para el dia", file=sys.stderr)
        return 1

    ruta_dia = os.path.join(ASSETS, "versiculos_del_dia.txt")
    with open(ruta_dia, "w", encoding="utf-8") as salida:
        for libro, capitulo, verso, cuerpo in elegidos:
            salida.write("%s %d:%d|%s\n" % (libro, capitulo, verso, cuerpo))
    print("lista del dia: %s (%d bytes)" % (ruta_dia, os.path.getsize(ruta_dia)))

    # Lista escogida: se copia el texto tal cual quedo en el corpus, sin retocar nada.
    indice = {"%s %d:%d" % (l, c, v): cuerpo for l, c, v, cuerpo in versiculos}
    with open(ESCOGIDOS, encoding="utf-8") as entrada:
        pedidas = [linea.strip() for linea in entrada if linea.strip()]
    escogidas = []
    faltan = []
    for referencia in pedidas:
        if referencia in indice:
            cuerpo = indice[referencia]
            quitar = QUITAR.get(referencia)
            if quitar:
                cuerpo = cuerpo.replace(quitar, "").strip()
            escogidas.append("%s|%s" % (referencia, cuerpo))
        else:
            faltan.append(referencia)
    if faltan:
        print("FALLO: no encontre %d referencias: %s" % (len(faltan), ", ".join(faltan[:10])), file=sys.stderr)
        return 1
    ruta_escogidas = os.path.join(ASSETS, "versiculos_escogidos.txt")
    with open(ruta_escogidas, "w", encoding="utf-8") as salida:
        salida.write("\n".join(escogidas) + "\n")
    print("lista escogida: %s (%d versiculos, %d bytes)" % (ruta_escogidas, len(escogidas), os.path.getsize(ruta_escogidas)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
