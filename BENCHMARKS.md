# ⚡ Benchmarks y Minado Real desde `nonce = 0`: Java 26 vs C++20 (Clang 23)

Documento técnico de las pruebas reales de rendimiento y extracción exhaustiva desde `nonce = 0` realizadas en este repositorio comparando **Java 26 puro** frente a **C++20 compilado con LLVM/Clang 23 (`-O3 -mavx2`)**, usando simultáneamente **todos los núcleos/hilos del procesador + la GPU integrada (OpenCL 3.0)**.

---

## 💻 Hardware y Condiciones de la Prueba

| Componente | Especificación exacta |
| :--- | :--- |
| **CPU** | `Intel(R) Core(TM) i7-8700` — **6 núcleos físicos / 12 hilos lógicos** |
| **Plan de energía / Frecuencia** | **75 % de potencia máxima** (`2.394 GHz` reales sobre `3.192 GHz` base — modo ahorro/equilibrado) |
| **GPU integrada (iGPU)** | `Intel(R) UHD Graphics 630` — **24 Compute Units (192 shaders)** @ `1200 MHz`, OpenCL 3.0 |
| **Toolchain Java** | Oracle JDK `26.0.2.1` (HotSpot 64-Bit Server VM + `java.lang.foreign` FFM API) |
| **Toolchain C++** | LLVM/Clang `23.1.2` (`-std=c++20 -O3 -mavx2 -march=native`) + `lld-link` *(sin Visual Studio ni Windows SDK)* |

---

## 🧠 Optimizaciones de Protocolo Aplicadas (100 % Real, Sin Atajos)

Todos los motores implementan el **protocolo real de cabecera de 80 bytes de Bitcoin** (`SHA256(SHA256(cabecera_80B))`) y pasan un *self-test* bit a bit contra bloques oficiales antes de medir:

1. **SHA-256 Midstate:** Los primeros 64 bytes de la cabecera (`Version` + `PrevBlock` + primeros 28 bytes de `MerkleRoot`) son constantes al variar el `nonce`, por lo que su primera compresión SHA-256 se calcula **una sola vez** (reduce de 3 a 2 bloques de compresión por intento: `-33 %` de trabajo).
2. **Precálculo de rondas `0..2` y `W[16..17]`:** Las palabras `W[0..2]` del segundo bloque (`merkle_tail`, `time`, `bits`) tampoco cambian con el `nonce`, permitiendo arrancar directamente en la ronda 3.
3. **Ventana deslizante de 16 registros (`W[16]`):** Reduce la presión de registros en Intel Gen9 GPU y en registros YMM de AVX2.
4. **Corte temprano matemático en ronda 60 de SHA-256 #2:** En Bitcoin (dificultad $\ge 1$), los 32 bits superiores del hash final Big-Endian deben ser `0x00000000`. Por la estructura de desplazamiento de SHA-256, el registro `h` tras la ronda 63 coincide exactamente con `e` tras la ronda 60, por lo que comprobar `e60 == -IV[7]` (`0xa41f32e7`) ahorra las rondas 61–63 sin perder ningún candidato. Todo candidato positivo se verifica después con **Doble SHA-256 completo de 256 bits (`Hash < Target`)** en CPU.
5. **Cola dinámica atómica (`CPU + iGPU` simultáneos):** Tanto los 12 hilos de CPU como la iGPU OpenCL toman lotes disjuntos desde un contador atómico a partir de `nonce = 0`, cubriendo el rango completo sin huecos ni trabajo duplicado.

---

## 📊 1. Comparativa de Potencia por Motor (Benchmark 3 s, CPU al 75 %)

| Motor evaluado | Java 26 (`HotSpot C2`) | C++20 (`Clang 23 -O3 -mavx2`) | Relación C++ / Java |
| :--- | :---: | :---: | :---: |
| **Java 1 hilo (`MessageDigest`, referencia inicial)** | `~0.95 MH/s` | — | — |
| **CPU Escalar Midstate (12 hilos)** | **`9.70 MH/s`** | **`9.95 MH/s`** | **`1.03×`** *(práctico empate)* |
| **CPU AVX2 8-Lane SIMD (12 hilos)** | `1.42 MH/s` *(Vector API)* | **`54.06 – 55.20 MH/s`** *(`<immintrin.h>`)* | **`38.9×`** *(y **`5.6×`** vs Java CPU)* |
| **iGPU OpenCL 3.0 (`Intel UHD 630`)** | **`32.13 MH/s`** *(Java FFM)* | **`32.43 MH/s`** *(C++ nativo)* | **`1.01×`** *(empate exacto en GPU)* |
| **🚀 HÍBRIDO TOTAL (12T CPU + iGPU)** | **`41.46 MH/s`** | **`87.17 MH/s`** (`55.20` + `31.97`) | **`2.10×` más rápido** |

### Conclusiones de arquitectura
- **En código escalar de CPU**, el JIT **HotSpot C2 de Java 26** rinde prácticamente igual que **Clang `-O3`** (`9.70` vs `9.95 MH/s`).
- **En la GPU integrada vía OpenCL 3.0**, llamar a `OpenCL.dll` desde Java 26 con la **Foreign Function & Memory API (`java.lang.foreign`)** tiene **0 % de penalización real** frente a C++ (`32.13` vs `32.43 MH/s`).
- **Donde C++ gana ampliamente** es en **SIMD AVX2 manual de 256 bits (`<immintrin.h>`)**: al usar `vpshufb`, `vpandn`, `vpsrld`+`vpslld` y mantener los 16 registros YMM sin *boxing*, los 12 hilos del i7-8700 (aún al 75 %) pasan de `9.95 MH/s` a **`55.20 MH/s`** (**5.5× más**), haciendo que en C++ la CPU aporte el **63 %** del trabajo total y la iGPU el **37 %** (en Java era al revés: 22 % CPU / 78 % iGPU).

---

## ⛏️ 2. Minado Real Exhaustivo desde `nonce = 0` (Cara a Cara)

En cada prueba se partió estrictamente desde **`nonce = 0`** hasta descubrir el nonce histórico real y validar `Hash == Hash oficial` y `Hash < Target`:

| Bloque Real de Bitcoin | Nonce Histórico | Java 26 Híbrido | C++20 Clang 23 Híbrido | Ganancia C++ |
| :--- | :---: | :---: | :---: | :---: |
| **🌟 #0 — Génesis** (`2009-01-03`) | `2,083,236,893` (`0x7c2bac1d`) | **`54.24 s`** (`38.48 MH/s`, pico `40.53`) · *iGPU* | **`24.16 s`** (`86.62 MH/s`, CPU `54.85` + iGPU `31.77`) · *iGPU* | **`2.25×`** |
| **📘 #286,819 — Blog Righto** (`2014-02-20`) | `856,192,328` (`0x33087548`) | **`22.12 s`** (`38.85 MH/s`, pico `40.35`) · *iGPU* | **`10.08 s`** (`85.75 MH/s`, CPU `54.53` + iGPU `31.22`) · *CPU AVX2 #7* | **`2.19×`** |
| **⚡ #982,613 — Actual** (`2027-01-01`) | `505,564,663` (`0x1e224df7`) | **`14.08 s`** (`36.35 MH/s`, pico `39.60`) · *iGPU* | **`6.03 s`** (`85.23 MH/s`, CPU `53.92` + iGPU `31.31`) · *iGPU* | **`2.33×`** |
| **🏁 #100,000 — Fin 2010** (`2010-12-29`) | `274,148,111` (`0x10572b0f`) | **`9.06 s`** (`32.98 MH/s`, pico `39.28`) · *CPU #6* | `~3.2 s` *(estimado a `86 MH/s`)* | — |

> **Nota educativa sobre bloques recientes (`#286,819` y `#982,613`):** En estas pruebas se logra encontrar el nonce real en segundos porque usamos la `Merkle Root` histórica que ya incluye el `extraNonce` ganador del minero original; de este modo solo se barre el espacio real de 32 bits del campo `nonce` (`0` hasta el nonce ganador).

---

## 🕰️ 3. Perspectiva Histórica: ¿Qué habría hecho esta PC (al 75 %) en 2009–2010?

| Época | Dificultad | Red global estimada | Con Java (`41.5 MH/s`) | Con C++ AVX2+iGPU (`87.2 MH/s`) |
| :--- | :---: | :---: | :--- | :--- |
| **Todo 2009** *(Satoshi / Hal Finney)* | `1` | `~2 – 7 MH/s` *(toda la red)* | **~6×–10× toda la red.** 1 bloque cada **`~1 min 44 s`** en D=1. | **~12×–20× toda la red.** 1 bloque cada **`~49 segundos`** en D=1. |
| **Julio 2010** *(primeros pools/GPUs)* | `~100` | `~700 MH/s` | ~1 bloque cada **`2.9 h`** (`~400 BTC/día`). | ~1 bloque cada **`1.4 h`** (`~850 BTC/día`). |
| **Dic. 2010** *(Bloque `#100,000`)* | `14,484` | `~104 GH/s` | ~1 bloque cada **`17.3 días`** (`~2.9 BTC/día`). | ~1 bloque cada **`8.2 días`** (`~6.1 BTC/día`). |
| **2027** *(Bloque `#982,613`)* | `~10^14` | Cientos de `EH/s` | Inviable en solitario (cientos de millones de años). | Inviable en solitario (cientos de millones de años). |

---

## ▶️ Cómo Reproducir las Pruebas

### 1. En Java 26 (integrado en `Verificador Bitcoin.jar`)
```powershell
# Benchmark (self-test + CPU + iGPU + Hibrido)
java --enable-native-access=ALL-UNNAMED -jar "Verificador Bitcoin.jar" --bench

# Minar bloques reales desde nonce = 0
java --enable-native-access=ALL-UNNAMED -jar "Verificador Bitcoin.jar" --mine-actual
java --enable-native-access=ALL-UNNAMED -jar "Verificador Bitcoin.jar" --mine-righto
java --enable-native-access=ALL-UNNAMED -jar "Verificador Bitcoin.jar" --mine-genesis
java --enable-native-access=ALL-UNNAMED -jar "Verificador Bitcoin.jar" --mine-100000
```

### 2. En C++20 con LLVM/Clang (Windows x64 sin Visual Studio ni Windows SDK)
```powershell
# Compilar con Clang 23 + llvm-dlltool + lld-link
.\benchmarks\cpp\build_clang.ps1

# Ejecutar benchmark y minados reales desde nonce = 0
.\benchmarks\cpp\build\minador_hibrido.exe --bench
.\benchmarks\cpp\build\minador_hibrido.exe --mine-actual
.\benchmarks\cpp\build\minador_hibrido.exe --mine-righto
.\benchmarks\cpp\build\minador_hibrido.exe --mine-genesis
```
