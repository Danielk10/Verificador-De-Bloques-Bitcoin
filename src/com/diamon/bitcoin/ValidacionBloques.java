package com.diamon.bitcoin;

import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin;
import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin.ResultadoMinado;
import com.diamon.utilidad.Binario;
import com.diamon.utilidad.FechaBitcoin;

/**
 * Catalogo de bloques reales de Bitcoin (antes de 2014, Righto 2014 y bloques recientes)
 * y suite de validacion/extraccion (busqueda de nonce) desde consola.
 */
public class ValidacionBloques {

	public static final BloqueBitcoin[] BLOQUES_REALES = new BloqueBitcoin[] {
			new BloqueBitcoin(
					"#0 - Genesis (2009-01-03)",
					0,
					1L,
					"0000000000000000000000000000000000000000000000000000000000000000",
					"4a5e1e4baab89f3a32518a88c31bc87f618f76673e2cc77ab2127b7afdeda33b",
					1231006505L,
					0x1d00ffffL,
					2083236893L,
					"000000000019d6689c085ae165831e934ff763ae46a2a6c172b3f1b60a8ce26f"
			),
			new BloqueBitcoin(
					"#170 - Primera TX P2P (2009-01-12)",
					170,
					1L,
					"000000002a22cfee1f2c846adbd12b3e183d4f97683f85dad08a79780a84bd55",
					"7dac2c5666815c17a3b36427de37bb9d2e2c5ccec3f8633eb91a4205cb4c10ff",
					1231731025L,
					0x1d00ffffL,
					1889418792L,
					"00000000d1145790a8694403d4063f323d499e655c83426834d4ce2f8dd4a2ee"
			),
			new BloqueBitcoin(
					"#286819 - Blog Righto (2014-02-20)",
					286819,
					2L,
					"000000000000000117c80378b8da0e33559b5997f2ad55e2f7d18ec1975b9717",
					"871714dcbae6c8193a2bb9b2a69fe1c0440399f38d94b3a0f1b447275a29978a",
					0x53058b35L,
					0x19015f53L,
					856192328L,
					"0000000000000000e067a478024addfecdc93628978aa52d91fabd4292982a50"
			),
			new BloqueBitcoin(
					"#840000 - Cuarto Halving (2024-04-20)",
					840000,
					0x2a5fe000L,
					"0000000000000000000172014ba58d66455762add0512355ad651207918494ab",
					"031b417c3a1828ddf3d6527fc210daafcc9218e81f98257f88d4d43bd7a5894f",
					1713571767L,
					0x17034219L,
					0xea63987dL,
					"0000000000000000000320283a032748cef8227873ff4872689bf23f1cda83a5"
			),
			new BloqueBitcoin(
					"#900000 - Hito (2025-06-06)",
					900000,
					0x20aba000L,
					"0000000000000000000196400396be46d0816dc462df4c3450972f589f4d7d24",
					"0cfb54e522b07bd1a381adc774ec1851590ef4c3add83958135106534569f970",
					1749188499L,
					0x17023774L,
					0x925fd07aL,
					"000000000000000000010538edbfd2d5b809a33dd83f284aeea41c6d0d96968a"
			),
			new BloqueBitcoin(
					"#982613 - Actual (2027-01-01)",
					982613,
					536936448L,
					"00000000000000000000ce90594ec700effa833e88a4a9a3408b43aa960a460e",
					"01377996ba5cf23d4e8110f383e4519a2c298a4fb3eb7907ca9e9724f99499c5",
					1798803706L,
					386021594L,
					505564663L,
					"0000000000000000000232dbcea47b836bbc3b6f0c44be6044a8265081427d0e"
			)
	};

	public static void main(String[] args) {
		CifradoSha256ProtocoloBitcoin cifrado = new CifradoSha256ProtocoloBitcoin();
		FechaBitcoin fecha = new FechaBitcoin();

		int fallos = 0;

		System.out.println("=== VALIDACION DE FECHAS (UTC vs America/Caracas) ===");
		// Demostracion del cambio historico de Venezuela (2016-05-01 07:00:00 UTC)
		long tsAntes = fecha.fechaLocalATimestamp(1, 5, 2016, 2, 29, 0, FechaBitcoin.ZONA_CARACAS);
		long tsDespues = fecha.fechaLocalATimestamp(1, 5, 2016, 3, 0, 0, FechaBitcoin.ZONA_CARACAS);
		System.out.println("Antes cambio (02:29 Caracas): " + tsAntes + " -> " + fecha.formatearUtc(tsAntes)
				+ " | " + fecha.formatearZona(tsAntes, FechaBitcoin.ZONA_CARACAS));
		System.out.println("Despues      (03:00 Caracas): " + tsDespues + " -> " + fecha.formatearUtc(tsDespues)
				+ " | " + fecha.formatearZona(tsDespues, FechaBitcoin.ZONA_CARACAS));
		System.out.println("Diferencia (debe ser 60s):    " + (tsDespues - tsAntes) + "s");
		if (tsDespues - tsAntes != 60L) {
			System.out.println("  [ERROR] La zona horaria no manejo el cambio historico correctamente.");
			fallos++;
		}
		System.out.println();

		System.out.println("=== VALIDACION Y EXTRACCION DE BLOQUES REALES DE BITCOIN ===");
		for (BloqueBitcoin b : BLOQUES_REALES) {
			System.out.println("------------------------------------------------------------");
			System.out.println("Bloque: " + b.nombre);
			System.out.println("  Fecha UTC:     " + fecha.formatearUtc(b.marcaDeTiempo));
			System.out.println("  Fecha Caracas: " + fecha.formatearZona(b.marcaDeTiempo, FechaBitcoin.ZONA_CARACAS));
			System.out.println("  Timestamp:     " + b.marcaDeTiempo + " (0x" + b.getMarcaDeTiempoHex() + ")");
			System.out.println("  Version:       0x" + b.getVersionHex() + " | Bits: 0x" + b.getBitsHex()
					+ " | Nonce: " + b.nonce + " (0x" + b.getNonceHex() + ")");

			String hashCalculado = cifrado.generarHashDeBloqueBitcoin(
					b.getVersionHex(),
					b.hashBloqueAnterior,
					b.merkleRoot,
					b.getMarcaDeTiempoHex(),
					b.getBitsHex(),
					b.getNonceHex()
			);
			String targetHex = cifrado.getBinario().obtenerObjetivoDeDificultad(b.getBitsHex());
			boolean coincideHash = hashCalculado.equalsIgnoreCase(b.hashEsperado);
			boolean cumplePoW = cifrado.cumpleDificultad(hashCalculado, b.getBitsHex());

			System.out.println("  Target:        " + targetHex);
			System.out.println("  Hash calculado:" + " " + hashCalculado);
			System.out.println("  Hash esperado: " + b.hashEsperado);
			System.out.println("  Hash coincide: " + (coincideHash ? "OK" : "FALLO"));
			System.out.println("  PoW (< target):" + " " + (cumplePoW ? "OK" : "FALLO"));

			// Simulacion de extraccion: buscar el nonce real en una ventana alrededor de su valor
			long ventana = 50_000L;
			long inicio = Math.max(0L, b.nonce - ventana);
			long fin = Math.min(CifradoSha256ProtocoloBitcoin.MAX_NONCE, b.nonce + ventana);
			ResultadoMinado res = cifrado.buscarNonce(
					b.version,
					b.hashBloqueAnterior,
					b.merkleRoot,
					b.marcaDeTiempo,
					b.bits,
					inicio,
					fin,
					null
			);
			double ms = res.duracionNanos / 1_000_000.0;
			double khs = (ms > 0) ? (res.intentos / ms) : 0;
			boolean extraidoOk = res.encontrado && res.nonce == b.nonce && res.hashHex.equalsIgnoreCase(b.hashEsperado);
			System.out.printf("  Extraccion (ventana %d..%d): %s | nonce=%d (0x%s) | %d intentos en %.2f ms (%.1f kH/s)%n",
					inicio, fin, extraidoOk ? "OK" : "FALLO", res.nonce, Binario.uint32AHex(res.nonce),
					res.intentos, ms, khs);

			if (!coincideHash || !cumplePoW || !extraidoOk) {
				fallos++;
			}
		}

		System.out.println("------------------------------------------------------------");
		if (fallos == 0) {
			System.out.println("RESULTADO FINAL: TODOS LOS BLOQUES Y FECHAS VALIDADOS CORRECTAMENTE.");
		} else {
			System.out.println("RESULTADO FINAL: " + fallos + " VALIDACION(ES) FALLARON.");
			System.exit(1);
		}
	}

}
