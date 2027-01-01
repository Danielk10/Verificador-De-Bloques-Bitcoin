<div align="center">

# ₿ Bitcoin Protocol Lab
### Verificador de Bloques · Laboratorio de Minado · Reloj UTC / Zonas Horarias

[![Java](https://img.shields.io/badge/Java-17%2B%20%7C%20JDK%2026-007396?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Protocolo](https://img.shields.io/badge/Bitcoin-Cabecera%2080%20Bytes-F7931A?style=for-the-badge&logo=bitcoin&logoColor=white)](https://developer.bitcoin.org/reference/block_chain.html#block-headers)
[![Criptografía](https://img.shields.io/badge/Hash-Doble%20SHA--256-1E40AF?style=for-the-badge)](#%EF%B8%8F-anatomía-de-la-cabecera-de-80-bytes)
[![Licencia](https://img.shields.io/badge/Licencia-Ver%20LICENSE-146C43?style=for-the-badge)](LICENSE)

Aplicación de escritorio en **Java (Swing estilo Windows 11)** creada con fines **académicos y prácticos** para entender, inspeccionar y validar el **protocolo real de Bitcoin** a nivel de bytes, basada en el artículo técnico de Ken Shirriff:  
📖 [*Bitcoin mining the hard way: the algorithms, protocols, and bytes*](https://www.righto.com/2014/02/bitcoin-mining-hard-way-algorithms.html) (`righto.com`).

</div>

---

## ✨ Módulos de la Aplicación

| Módulo | Qué puedes explorar y aprender |
| :--- | :--- |
| 🔍 **Verificador (80 Bytes)** | Inspecciona los 6 campos reales de una cabecera Bitcoin, compara **Big-Endian** (exploradores) vs **Little-Endian** (cabecera interna), visualiza los **80 bytes coloreados** por campo y sigue el pipeline completo: `SHA-256 #1` → `SHA-256 #2 (LE)` → `Hash Final (BE)` → `Target (nBits)` + veredicto de Prueba de Trabajo (`Hash < Target`). Incluye botones interactivos **`(?)`** en cada campo. |
| ⛏️ **Laboratorio de Minado** | Experimenta el **efecto avalancha** probando `Nonce ± 1` y ejecuta el bucle real de minado en Java (reutilizando `ByteBuffer` y `MessageDigest` sin crear `BigInteger` en caliente, alcanzando **~900–995 kH/s** en un solo núcleo), con botón para iniciar 50 000 intentos antes del nonce real y consola en vivo. |
| 🕒 **Reloj UTC y Venezuela** | Integra el antiguo proyecto `Fecha-Bitcoin` usando `java.time` + base histórica **IANA**. Convierte `Unix UTC / Hex BE / Hex LE ↔ Fecha local` en cualquier país del mundo e incluye una demostración interactiva del cambio horario histórico de **Venezuela (`America/Caracas`)**. |
| 📚 **Guía del Protocolo** | Referencia académica integrada con 6 temas técnicos: *Cabecera de 80 bytes*, *Little vs Big-Endian*, *Nonce y PoW*, *Fórmula de `nBits → Target`*, *Tiempo Unix UTC y Venezuela*, y *Equivalencia Python (`righto.com`) vs Java*. |

---

## 🧩 Anatomía de la Cabecera de 80 Bytes

Bitcoin solo hashea los **80 bytes** de la cabecera del bloque (en orden **Little-Endian**), aplicando `SHA256(SHA256(cabecera_80B))`:

| Offsets | Tamaño | Campo | Orden en Cabecera | Descripción |
| :---: | :---: | :--- | :---: | :--- |
| `0..3` | `4 B` | 🟦 **Version** | Little-Endian | Reglas de consenso y bits de señalización (BIP9 / AsicBoost). |
| `4..35` | `32 B` | 🟪 **Previous Block Hash** | Little-Endian | Hash del bloque anterior; encadena criptográficamente los bloques. |
| `36..67` | `32 B` | 🟩 **Merkle Root** | Little-Endian | Raíz del árbol de Merkle (Doble SHA-256) de todas las transacciones. |
| `68..71` | `4 B` | 🟨 **Timestamp (`time`)** | Little-Endian | Segundos enteros Unix **siempre en UTC** (`uint32` sin signo). |
| `72..75` | `4 B` | 🟥 **Bits (`nBits`)** | Little-Endian | Objetivo de dificultad compacto: `Target = mantisa × 2^(8 × (exponente - 3))`. |
| `76..79` | `4 B` | 🟩 **Nonce** | Little-Endian | Contador `0..4,294,967,295` que los mineros varían hasta lograr `Hash < Target`. |

---

## 🇻🇪 Tiempo Unix UTC y el Cambio Horario de Venezuela

El protocolo Bitcoin **nunca guarda zona horaria**: el campo `time` siempre almacena segundos Unix en **UTC** desde el `1970-01-01 00:00:00 UTC`.

El antiguo repositorio `Fecha-Bitcoin` nació porque en Venezuela (`America/Caracas`) existió un cambio horario oficial que desfasaba 30 minutos (1 800 s) los bloques anteriores a mayo de 2016 cuando se usaba `java.util.Date`:

| Etapa histórica en Venezuela | Huso oficial (IANA) | Bloques de ejemplo |
| :--- | :---: | :--- |
| Hasta `09/12/2007` | `UTC-04:00` | Anterior al nacimiento de Bitcoin |
| `09/12/2007` → `01/05/2016 02:29:59` | **`UTC-04:30`** | Génesis `#0` (2009), `#170` (2009), Righto `#286819` (2014) |
| Desde `01/05/2016 03:00:00` → Hoy | **`UTC-04:00`** | Halving `#840000` (2024), `#900000` (2025), `#982613` (2027) |

Con `java.time` (`ZoneOffset.UTC` y `ZoneId`), la conversión es exacta en **Venezuela y en cualquier país del mundo**, sin ajustes manuales de `-30` minutos.

---

## ✅ Bloques Reales Validados (Hash + PoW + Extracción de Nonce)

Todos estos bloques reales de la red principal de Bitcoin están incluidos en la aplicación y verificados tanto en la UI como en el modo consola (`--validar`):

| Altura | Hito | Fecha (UTC) | Nonce (Hex) | Verificación |
| :---: | :--- | :---: | :---: | :---: |
| **#0** | 🌟 Bloque Génesis (Satoshi Nakamoto) | `2009-01-03 18:15:05 UTC` | `0x7c2bac1d` | ✅ Hash + PoW + Nonce |
| **#170** | 💸 Primera transacción P2P (Satoshi → Hal Finney) | `2009-01-12 03:30:25 UTC` | `0x709e3e28` | ✅ Hash + PoW + Nonce |
| **#286819** | 📘 Ejemplo oficial del blog de Righto | `2014-02-20 04:57:25 UTC` | `0x33087548` | ✅ Hash + PoW + Nonce |
| **#840000** | 🪙 Cuarto Halving de Bitcoin | `2024-04-20 00:09:27 UTC` | `0xea63987d` | ✅ Hash + PoW + Nonce |
| **#900000** | 🏁 Bloque hito 900K | `2025-06-06 05:41:39 UTC` | `0x925fd07a` | ✅ Hash + PoW + Nonce |
| **#982613** | ⚡ Bloque reciente de la red principal | `2027-01-01 11:41:46 UTC` | `0x1e224df7` | ✅ Hash + PoW + Nonce |

---

## 🚀 Cómo Ejecutar y Compilar

### Requisitos
- **Java JDK 17 o superior** (compilado y probado con **JDK 26**, sin dependencias externas).

### Ejecutar el `.jar` incluido
```bash
# Abrir la aplicación gráfica (Windows 11 UI)
java -jar "Verificador Bitcoin.jar"

# Ejecutar la suite de validación por consola (6 bloques reales + salto horario Venezuela)
java -jar "Verificador Bitcoin.jar" --validar
```

### Compilar desde el código fuente (PowerShell / Bash)
```powershell
mkdir bin -Force
javac -encoding UTF-8 -d bin (Get-ChildItem -Recurse -Filter *.java src).FullName
jar cfe "Verificador Bitcoin.jar" com.diamon.bitcoin.Verificador -C bin .
java -jar "Verificador Bitcoin.jar" --validar
```

---

## 📁 Estructura del Proyecto

```text
src/com/diamon/
├── bitcoin/
│   ├── BloqueBitcoin.java                  # Modelo inmutable de los 6 campos de cabecera
│   ├── ValidacionBloques.java              # Catálogo de bloques reales y suite CLI (--validar)
│   └── Verificador.java                    # Punto de entrada (GUI Windows / modo CLI)
├── cifrado/
│   └── CifradoSha256ProtocoloBitcoin.java  # Cabecera 80B, Doble SHA-256, inspector y minador
├── ui/
│   ├── EstiloWindows.java                  # Sistema de diseño Windows 11 Fluent (tarjetas, botones, banners)
│   ├── VentanaMinador.java                 # Shell principal con barra lateral de navegación
│   ├── PanelVerificador.java               # Módulo 1: Verificador e inspector coloreado de 80 bytes
│   ├── PanelMinado.java                    # Módulo 2: Laboratorio de Nonce, Avalancha y Minado CPU
│   ├── PanelReloj.java                     # Módulo 3: Reloj Unix UTC y zonas horarias (caso Venezuela)
│   └── PanelGuia.java                      # Módulo 4: Guía académica del protocolo (righto.com)
└── utilidad/
    ├── Binario.java                        # Hex/bytes, endianness y expansión/comparación de nBits
    └── FechaBitcoin.java                   # Conversor moderno java.time (UTC e histórico IANA)
```

---

## 🌿 Ramas del Repositorio

- `main`: versión moderna unificada (**Bitcoin Protocol Lab** con UI estilo Windows 11 y `Fecha-Bitcoin` integrado).
- `backup-original`: respaldo histórico del código original antes de la refactorización.

## 📄 Licencia

Distribuido bajo la licencia incluida en el archivo [LICENSE](LICENSE).
