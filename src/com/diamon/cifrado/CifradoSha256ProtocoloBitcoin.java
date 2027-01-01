package com.diamon.cifrado;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.atomic.AtomicBoolean;

import com.diamon.utilidad.Binario;

/**
 * Construye la cabecera de 80 bytes de un bloque Bitcoin, calcula su doble SHA-256,
 * expone todos los pasos intermedios del protocolo (big-endian vs little-endian),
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
	 * Resultado completo e inspeccionable de la verificacion de una cabecera de 80 bytes.
	 */
	public static final class ResultadoVerificacion {
		public final long version;
		public final long marcaDeTiempo;
		public final long bits;
		public final long nonce;

		public final String versionHexBE;
		public final String versionHexLE;
		public final String prevBlockHexBE;
		public final String prevBlockHexLE;
		public final String merkleRootHexBE;
		public final String merkleRootHexLE;
		public final String timeHexBE;
		public final String timeHexLE;
		public final String bitsHexBE;
		public final String bitsHexLE;
		public final String nonceHexBE;
		public final String nonceHexLE;

		public final byte[] cabecera80Bytes;
		public final byte[] primerSha256;
		public final byte[] segundoSha256LE;
		public final byte[] hashFinalBE;
		public final byte[] targetBE;

		public final int exponenteBits;
		public final long mantisaBits;
		public final boolean cumpleDificultad;
		public final int cerosHexIniciales;

		public ResultadoVerificacion(long version, long marcaDeTiempo, long bits, long nonce,
				String versionHexBE, String versionHexLE,
				String prevBlockHexBE, String prevBlockHexLE,
				String merkleRootHexBE, String merkleRootHexLE,
				String timeHexBE, String timeHexLE,
				String bitsHexBE, String bitsHexLE,
				String nonceHexBE, String nonceHexLE,
				byte[] cabecera80Bytes, byte[] primerSha256, byte[] segundoSha256LE,
				byte[] hashFinalBE, byte[] targetBE,
				int exponenteBits, long mantisaBits, boolean cumpleDificultad, int cerosHexIniciales) {
			this.version = version;
			this.marcaDeTiempo = marcaDeTiempo;
			this.bits = bits;
			this.nonce = nonce;
			this.versionHexBE = versionHexBE;
			this.versionHexLE = versionHexLE;
			this.prevBlockHexBE = prevBlockHexBE;
			this.prevBlockHexLE = prevBlockHexLE;
			this.merkleRootHexBE = merkleRootHexBE;
			this.merkleRootHexLE = merkleRootHexLE;
			this.timeHexBE = timeHexBE;
			this.timeHexLE = timeHexLE;
			this.bitsHexBE = bitsHexBE;
			this.bitsHexLE = bitsHexLE;
			this.nonceHexBE = nonceHexBE;
			this.nonceHexLE = nonceHexLE;
			this.cabecera80Bytes = cabecera80Bytes;
			this.primerSha256 = primerSha256;
			this.segundoSha256LE = segundoSha256LE;
			this.hashFinalBE = hashFinalBE;
			this.targetBE = targetBE;
			this.exponenteBits = exponenteBits;
			this.mantisaBits = mantisaBits;
			this.cumpleDificultad = cumpleDificultad;
			this.cerosHexIniciales = cerosHexIniciales;
		}

		public String getCabeceraHex() {
			return Binario.bytesToHex(cabecera80Bytes);
		}

		public String getPrimerSha256Hex() {
			return Binario.bytesToHex(primerSha256);
		}

		public String getSegundoSha256LEHex() {
			return Binario.bytesToHex(segundoSha256LE);
		}

		public String getHashFinalBEHex() {
			return Binario.bytesToHex(hashFinalBE);
		}

		public String getTargetBEHex() {
			return Binario.bytesToHex(targetBE);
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

	private static String uint32ALittleEndianHex(long valor) {
		byte[] b = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt((int) (valor & 0xFFFFFFFFL)).array();
		return Binario.bytesToHex(b);
	}

	/**
	 * Ejecuta la inspeccion completa paso a paso de una cabecera Bitcoin (80 bytes).
	 */
	public ResultadoVerificacion inspeccionarCabecera(long version, String hashBloqueAnteriorHex, String merkleRootHex,
			long marcaDeTiempoSegundos, long bits, long nonce) {
		byte[] prevBE = Binario.hexToBytes(hashBloqueAnteriorHex);
		if (prevBE.length != 32) {
			throw new IllegalArgumentException(
					"Hash del bloque anterior debe tener 32 bytes (64 caracteres hex); recibidos: " + prevBE.length);
		}
		byte[] merkleBE = Binario.hexToBytes(merkleRootHex);
		if (merkleBE.length != 32) {
			throw new IllegalArgumentException(
					"Merkle Root debe tener 32 bytes (64 caracteres hex); recibidos: " + merkleBE.length);
		}

		byte[] prevLE = Binario.invertirBytes(prevBE);
		byte[] merkleLE = Binario.invertirBytes(merkleBE);

		ByteBuffer buffer = ByteBuffer.allocate(80).order(ByteOrder.LITTLE_ENDIAN);
		buffer.putInt((int) (version & 0xFFFFFFFFL));
		buffer.put(prevLE);
		buffer.put(merkleLE);
		buffer.putInt((int) (marcaDeTiempoSegundos & 0xFFFFFFFFL));
		buffer.putInt((int) (bits & 0xFFFFFFFFL));
		buffer.putInt((int) (nonce & 0xFFFFFFFFL));
		byte[] cabecera = buffer.array();

		MessageDigest sha256 = crearSha256();
		byte[] sha1 = sha256.digest(cabecera);
		byte[] sha2LE = sha256.digest(sha1);
		byte[] hashBE = Binario.invertirBytes(sha2LE);
		byte[] targetBE = Binario.compactBitsATargetBytes(bits);

		boolean cumple = Binario.esHashMenorQueTarget(sha2LE, targetBE);
		String hashHex = Binario.bytesToHex(hashBE);
		int ceros = 0;
		while (ceros < hashHex.length() && hashHex.charAt(ceros) == '0') {
			ceros++;
		}

		int exponente = (int) ((bits >>> 24) & 0xFF);
		long mantisa = bits & 0x00FFFFFFL;

		return new ResultadoVerificacion(
				version & 0xFFFFFFFFL,
				marcaDeTiempoSegundos & 0xFFFFFFFFL,
				bits & 0xFFFFFFFFL,
				nonce & 0xFFFFFFFFL,
				Binario.uint32AHex(version),
				uint32ALittleEndianHex(version),
				Binario.bytesToHex(prevBE),
				Binario.bytesToHex(prevLE),
				Binario.bytesToHex(merkleBE),
				Binario.bytesToHex(merkleLE),
				Binario.uint32AHex(marcaDeTiempoSegundos),
				uint32ALittleEndianHex(marcaDeTiempoSegundos),
				Binario.uint32AHex(bits),
				uint32ALittleEndianHex(bits),
				Binario.uint32AHex(nonce),
				uint32ALittleEndianHex(nonce),
				cabecera,
				sha1,
				sha2LE,
				hashBE,
				targetBE,
				exponente,
				mantisa,
				cumple,
				ceros
		);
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
