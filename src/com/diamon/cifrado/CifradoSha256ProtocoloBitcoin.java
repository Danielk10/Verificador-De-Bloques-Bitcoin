package com.diamon.cifrado;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.atomic.AtomicBoolean;

import com.diamon.utilidad.Binario;

/**
 * Construye la cabecera de 80 bytes de un bloque Bitcoin, calcula su doble SHA-256,
 * valida la prueba de trabajo (hash < target) y permite buscar el nonce valido.
 */
public class CifradoSha256ProtocoloBitcoin {

	public static final long MAX_NONCE = 0xFFFFFFFFL;

	private final Binario binario;

	public CifradoSha256ProtocoloBitcoin() {
		this.binario = new Binario();
	}

	public static MessageDigest crearSha256() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("Algoritmo SHA-256 no disponible en esta JVM.", e);
		}
	}

	/**
	 * Construye la cabecera binaria de 80 bytes en el formato interno de Bitcoin (little-endian).
	 */
	public byte[] construirCabecera(long version, String hashBloqueAnteriorHex, String merkleRootHex,
			long marcaDeTiempoSegundos, long bits, long nonce) {
		byte[] prevBlockLE = validarYInvertir32Bytes(hashBloqueAnteriorHex, "Hash del bloque anterior");
		byte[] merkleRootLE = validarYInvertir32Bytes(merkleRootHex, "Merkle Root");

		ByteBuffer buffer = ByteBuffer.allocate(80).order(ByteOrder.LITTLE_ENDIAN);
		buffer.putInt((int) (version & 0xFFFFFFFFL));
		buffer.put(prevBlockLE);
		buffer.put(merkleRootLE);
		buffer.putInt((int) (marcaDeTiempoSegundos & 0xFFFFFFFFL));
		buffer.putInt((int) (bits & 0xFFFFFFFFL));
		buffer.putInt((int) (nonce & 0xFFFFFFFFL));
		return buffer.array();
	}

	private byte[] validarYInvertir32Bytes(String hex, String nombreCampo) {
		byte[] bytes = Binario.hexToBytes(hex);
		if (bytes.length != 32) {
			throw new IllegalArgumentException(
					nombreCampo + " debe tener exactamente 32 bytes (64 caracteres hex); recibidos: " + bytes.length);
		}
		return Binario.invertirBytes(bytes);
	}

	/**
	 * Ejecuta doble SHA-256 reutilizando la instancia MessageDigest proporcionada.
	 * Nota: devuelve el hash en orden interno (little-endian respecto a como se muestra en exploradores).
	 */
	public byte[] dobleSha256(byte[] datos, MessageDigest sha256) {
		sha256.reset();
		byte[] primero = sha256.digest(datos);
		return sha256.digest(primero);
	}

	/**
	 * Genera el hash de cabecera en formato de explorador (big-endian, 64 caracteres hex).
	 */
	public String generarHashDeBloqueBitcoin(String versionDeProtocoloBitcoinHexadecimal,
			String hashDeBloqueAnteriorHexadecimal, String merkleRootHexadecimal, String marcaDeTiempoHexadecimal,
			String bitsHexadecimal, String nonceHexadecimal) {
		long version = binario.hexadecimalDecimalOchoDigitos4Bytes(versionDeProtocoloBitcoinHexadecimal);
		long tiempo = binario.hexadecimalDecimalOchoDigitos4Bytes(marcaDeTiempoHexadecimal);
		long bits = binario.hexadecimalDecimalOchoDigitos4Bytes(bitsHexadecimal);
		long nonce = binario.hexadecimalDecimalOchoDigitos4Bytes(nonceHexadecimal);

		byte[] cabecera = construirCabecera(version, hashDeBloqueAnteriorHexadecimal, merkleRootHexadecimal, tiempo,
				bits, nonce);
		byte[] hashLE = dobleSha256(cabecera, crearSha256());
		return Binario.bytesToHex(Binario.invertirBytes(hashLE));
	}

	/**
	 * Verifica si un hash (en formato explorador big-endian) cumple la dificultad indicada por nBits.
	 */
	public boolean cumpleDificultad(String hashBigEndianHex, String bitsHexadecimal) {
		byte[] hashBE = Binario.hexToBytes(hashBigEndianHex);
		if (hashBE.length != 32) {
			throw new IllegalArgumentException("El hash debe tener 32 bytes (64 caracteres hex).");
		}
		byte[] targetBE = Binario.compactBitsATargetBytes(binario.hexadecimalDecimalOchoDigitos4Bytes(bitsHexadecimal));
		return Binario.esHashBigEndianMenorQueTarget(hashBE, targetBE);
	}

	/**
	 * Resultado de una busqueda de nonce.
	 */
	public static final class ResultadoMinado {
		public final boolean encontrado;
		public final long nonce;
		public final String hashHex;
		public final long intentos;
		public final long duracionNanos;

		public ResultadoMinado(boolean encontrado, long nonce, String hashHex, long intentos, long duracionNanos) {
			this.encontrado = encontrado;
			this.nonce = nonce;
			this.hashHex = hashHex;
			this.intentos = intentos;
			this.duracionNanos = duracionNanos;
		}
	}

	/**
	 * Busca un nonce valido en el rango [nonceInicio, nonceFin] reutilizando el buffer de 80 bytes
	 * y MessageDigest, comparando directamente bytes contra el target.
	 */
	public ResultadoMinado buscarNonce(long version, String hashBloqueAnteriorHex, String merkleRootHex,
			long marcaDeTiempoSegundos, long bits, long nonceInicio, long nonceFin, AtomicBoolean cancelar) {
		long inicio = Math.max(0L, nonceInicio);
		long fin = Math.min(MAX_NONCE, nonceFin);

		byte[] cabecera = construirCabecera(version, hashBloqueAnteriorHex, merkleRootHex, marcaDeTiempoSegundos, bits,
				inicio);
		ByteBuffer buffer = ByteBuffer.wrap(cabecera).order(ByteOrder.LITTLE_ENDIAN);
		byte[] targetBE = Binario.compactBitsATargetBytes(bits);
		MessageDigest sha256 = crearSha256();

		long t0 = System.nanoTime();
		long intentos = 0;

		for (long nonce = inicio; nonce <= fin; nonce++) {
			if (cancelar != null && cancelar.get()) {
				return new ResultadoMinado(false, nonce, "", intentos, System.nanoTime() - t0);
			}
			buffer.putInt(76, (int) (nonce & 0xFFFFFFFFL));
			byte[] hashLE = dobleSha256(cabecera, sha256);
			intentos++;
			if (Binario.esHashMenorQueTarget(hashLE, targetBE)) {
				String hashHex = Binario.bytesToHex(Binario.invertirBytes(hashLE));
				return new ResultadoMinado(true, nonce, hashHex, intentos, System.nanoTime() - t0);
			}
		}

		return new ResultadoMinado(false, fin, "", intentos, System.nanoTime() - t0);
	}

	public Binario getBinario() {
		return binario;
	}

}
