# Bitcoin Protocol Lab — Verificador, Minador y Reloj UTC

Aplicación de escritorio en Java (Swing estilo Windows 11) diseñada para **aprender e inspeccionar el protocolo real de Bitcoin**, basada en el artículo técnico de Ken Shirriff (*"Bitcoin mining the hard way: the algorithms, protocols, and bytes"*, `righto.com`).

Integra en un solo proyecto el verificador/minador de cabeceras de **80 bytes** y el antiguo repositorio `Fecha-Bitcoin` (ahora usando `java.time` + base histórica IANA para Venezuela y todos los países).

## Módulos de la aplicación

1. **Verificador y Anatomía de 80 Bytes (`PanelVerificador`)**
   - Inspección interactiva de los 6 campos reales (`Version`, `Previous Block Hash`, `Merkle Root`, `Timestamp`, `Bits`, `Nonce`) con botones de ayuda `(?)`.
   - Conversión en vivo **Big-Endian (exploradores) ↔ Little-Endian (cabecera interna)**.
   - Visor coloreado de los **80 bytes exactos** serializados que se pasan a SHA-256.
   - Pipeline completo paso a paso: `SHA-256 #1` → `SHA-256 #2 (LE)` → `Hash Final (BE)` → `Target` expandido desde `nBits` + veredicto de Prueba de Trabajo (`Hash < Target`).
2. **Laboratorio de Minado, Nonce y Efecto Avalancha (`PanelMinado`)**
   - Experimentación con `Nonce ± 1` para observar el efecto avalancha del Doble SHA-256.
   - Bucle de minado real en Java (reutilizando el `ByteBuffer` de 80 bytes y `MessageDigest`, sin `BigInteger` en caliente) con consola en vivo y botón para iniciar cerca del nonce real.
3. **Reloj Bitcoin (UTC) y Zonas Horarias (`PanelReloj`)**
   - Conversor bidireccional entre **Tiempo Unix (UTC)**, hexadecimal 4B Big-Endian/Little-Endian y fechas en cualquier zona horaria IANA del mundo.
   - Explicación visual y prueba interactiva del cambio horario histórico de **Venezuela (`America/Caracas`)**: `UTC-04:30` entre `09/12/2007` y `01/05/2016 02:29:59`, y `UTC-04:00` desde `01/05/2016 03:00:00`.
4. **Guía Académica del Protocolo (`PanelGuia`)**
   - Referencia técnica de los 80 bytes, Little-Endian vs Big-Endian, Nonce/PoW, fórmula `nBits → Target`, consenso de tiempo UTC y equivalencia Python (`righto.com`) vs Java.

## Bloques reales incluidos y validados

- **#0** — Génesis (`2009-01-03 18:15:05 UTC`)
- **#170** — Primera TX P2P (`2009-01-12 03:30:25 UTC`)
- **#286819** — Bloque del blog de Righto (`2014-02-20 04:57:25 UTC`)
- **#840000** — Cuarto Halving (`2024-04-20 00:09:27 UTC`)
- **#900000** — Bloque hito (`2025-06-06 05:41:39 UTC`)
- **#982613** — Bloque reciente (`2027-01-01 11:41:46 UTC`)

## Ejecución

```bash
# Abrir la aplicación gráfica
java -jar "Verificador Bitcoin.jar"

# Ejecutar la validación por consola de los 6 bloques reales y fechas UTC/Caracas
java -jar "Verificador Bitcoin.jar" --validar
```
