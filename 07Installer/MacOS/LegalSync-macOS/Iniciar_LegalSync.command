#!/bin/bash
# =============================================================================
# LegalSync v2.0 - Lanzador Portable para macOS
# Estudio Juridico Torres Jimenez & Asociados | Equipo CodeLex - ESPE
# =============================================================================

cd "$(dirname "$0")" || exit 1

# Si macOS dispone de /usr/libexec/java_home, priorizar JDK 24 o superior
if [ -x "/usr/libexec/java_home" ]; then
    JDK24_HOME=$(/usr/libexec/java_home -v 24+ 2>/dev/null)
    if [ -n "$JDK24_HOME" ] && [ -x "$JDK24_HOME/bin/java" ]; then
        export JAVA_HOME="$JDK24_HOME"
        export PATH="$JAVA_HOME/bin:$PATH"
    fi
fi

if ! command -v java >/dev/null 2>&1; then
    echo "================================================================"
    echo " [ERROR] No se detecto Java (JDK 24 o superior) en este Mac."
    echo " Instale Java SE 24 o superior y vuelva a abrir LegalSync."
    echo "================================================================"
    if command -v osascript >/dev/null 2>&1; then
        osascript -e 'display alert "LegalSync — Java JDK 24 Requerido" message "No se detectó Java (JDK 24 o superior) instalado en este Mac. Por favor, instale JDK 24+ y vuelva a ejecutar Iniciar_LegalSync.command." as critical' >/dev/null 2>&1
    fi
    read -r -p "Presione Enter para cerrar..." _
    exit 1
fi

JAVA_MAJOR=$(java -version 2>&1 | awk -F '[" ._-]+' 'NR==1 { if ($2 == "1") print $3; else print $2 }')
if [ -n "$JAVA_MAJOR" ] && [ "$JAVA_MAJOR" -lt 24 ] 2>/dev/null; then
    echo "================================================================"
    echo " [AVISO] Se detecto Java $JAVA_MAJOR, pero LegalSync requiere JDK 24+."
    echo " Actualice su JDK a la version 24 o superior para continuar."
    echo "================================================================"
    if command -v osascript >/dev/null 2>&1; then
        osascript -e "display alert \"LegalSync — JDK 24 o superior requerido\" message \"Se detectó Java $JAVA_MAJOR, pero LegalSync fue compilado para JDK 24 o superior. Instale JDK 24+ e intente nuevamente.\" as critical" >/dev/null 2>&1
    fi
    read -r -p "Presione Enter para cerrar..." _
    exit 1
fi

if [ ! -f "LegalSync.jar" ]; then
    echo "[ERROR] No se encontro LegalSync.jar en $(pwd)"
    read -r -p "Presione Enter para cerrar..." _
    exit 1
fi

echo "Iniciando LegalSync v2.0..."
exec java -Dfile.encoding=UTF-8 -jar LegalSync.jar
