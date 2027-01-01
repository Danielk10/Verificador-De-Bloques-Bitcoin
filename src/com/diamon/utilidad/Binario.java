package com.diamon.utilidad;

import java.math.BigInteger;

/**
 * Utilidades de conversion hexadecimal, orden de bytes (big-endian / little-endian)
 * y calculo del objetivo de dificultad (target) a partir del campo compacto nBits.
 */
public class Binario {

	private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();

	public Binario() {
	}

	public static String limpiarHex(String hex) {
		if (hex == null) {
			throw new IllegalArgumentException("El valor hexadecimal no puede ser nulo.");
		}
		String limpio = hex.trim().replaceAll("\\s+", "");
		if (limpio.startsWith("0x") || limpio.startsWith("0X")) {
			limpio = limpio.substring(2);
		}
		return limpio.toLowerCase();
	}

	public static byte[] hexToBytes(String hex) {
		String limpio = limpiarHex(hex);
		if (limpio.isEmpty() || (limpio.length() % 2 != 0)) {
			throw new IllegalArgumentException("Longitud hexadecimal invalida: " + limpio.length());
		}
		byte[] bytes = new byte[limpio.length() / 2];
		for (int i = 0; i < bytes.length; i++) {
			int hi = Character.digit(limpio.charAt(i * 2), 16);
			int lo = Character.digit(limpio.charAt(i * 2 + 1), 16);
			if (hi == -1 || lo == -1) {
				throw new IllegalArgumentException("Caracter hexadecimal invalido en: " + limpio);
			}
			bytes[i] = (byte) ((hi << 4) | lo);
		}
		return bytes;
	}

	public static String bytesToHex(byte[] bytes) {
		char[] out = new char[bytes.length * 2];
		for (int i = 0; i < bytes.length; i++) {
			int v = bytes[i] & 0xFF;
			out[i * 2] = HEX_DIGITS[v >>> 4];
			out[i * 2 + 1] = HEX_DIGITS[v & 0x0F];
		}
		return new String(out);
	}

	public static byte[] invertirBytes(byte[] datos) {
		byte[] invertido = new byte[datos.length];
		for (int i = 0; i < datos.length; i++) {
			invertido[i] = datos[datos.length - 1 - i];
		}
		return invertido;
	}

	public byte[] bytesNoInvertidosBigEndian(String numeroHexadecimal) {
		return hexToBytes(numeroHexadecimal);
	}

	public byte[] bytesInvertidosLittleEndian(String numeroHexadecimal) {
		return invertirBytes(hexToBytes(numeroHexadecimal));
	}

	public long hexadecimalDecimalOchoDigitos4Bytes(String numeroHexadecimal) {
		String limpio = limpiarHex(numeroHexadecimal);
		if (limpio.isEmpty() || limpio.length() > 8) {
			throw new IllegalArgumentException("Se esperaba un valor hex de 1 a 8 digitos (4 bytes): " + numeroHexadecimal);
		}
		return Long.parseUnsignedLong(limpio, 16);
	}

	public String decimalHexadecimal4Bytes(String numeroDecimalTexto) {
		long valor = Long.parseUnsignedLong(numeroDecimalTexto.trim());
		if (valor < 0 || valor > 0xFFFFFFFFL) {
			throw new IllegalArgumentException("Valor uint32 fuera de rango (0..4294967295): " + valor);
		}
		return String.format("%08x", valor);
	}

	public static String uint32AHex(long valor) {
		return String.format("%08x", valor & 0xFFFFFFFFL);
	}

	public String hexadecimal4BytesAHexadecimal32Bytes(String numeroHexadecimal) {
		String limpio = limpiarHex(numeroHexadecimal);
		if (limpio.length() > 64) {
			throw new IllegalArgumentException("El valor excede 32 bytes (64 caracteres hex): " + limpio);
		}
		return String.format("%64s", limpio).replace(' ', '0');
	}

	public String hexadecimalDecimalGigante(String textoHexadecimal) {
		String limpio = limpiarHex(textoHexadecimal);
		if (limpio.isEmpty()) {
			return "0";
		}
		return new BigInteger(limpio, 16).toString();
	}

	public String decimalGiganteHexadecimal(String numeroDecimal) {
		return new BigInteger(numeroDecimal.trim()).toString(16);
	}

	/**
	 * Expande el formato compacto nBits (32 bits) a un target big-endian de 32 bytes.
	 */
	public static byte[] compactBitsATargetBytes(long bitsUnsigned) {
		int exponente = (int) ((bitsUnsigned >>> 24) & 0xFF);
		long mantisa = bitsUnsigned & 0x00FFFFFFL;

		if ((mantisa & 0x00800000L) != 0) {
			throw new IllegalArgumentException("El formato compacto nBits tiene bit de signo negativo.");
		}

		BigInteger target;
		if (exponente <= 3) {
			target = BigInteger.valueOf(mantisa >>> (8 * (3 - exponente)));
		} else {
			target = BigInteger.valueOf(mantisa).shiftLeft(8 * (exponente - 3));
		}

		byte[] targetBytes = new byte[32];
		byte[] crudo = target.toByteArray();
		int inicioCrudo = (crudo.length > 0 && crudo[0] == 0) ? 1 : 0;
		int len = crudo.length - inicioCrudo;
		if (len > 32) {
			throw new IllegalArgumentException("El target excede 256 bits.");
		}
		System.arraycopy(crudo, inicioCrudo, targetBytes, 32 - len, len);
		return targetBytes;
	}

	public String obtenerObjetivoDeDificultad(String bitsHexadecimal) {
		long bits = hexadecimalDecimalOchoDigitos4Bytes(bitsHexadecimal);
		return bytesToHex(compactBitsATargetBytes(bits));
	}

	/**
	 * Compara un hash SHA-256 en orden interno (little-endian) contra el target (big-endian)
	 * sin asignar objetos BigInteger ni String.
	 */
	public static boolean esHashMenorQueTarget(byte[] hashLittleEndian, byte[] targetBigEndian) {
		for (int i = 0; i < 32; i++) {
			int h = hashLittleEndian[31 - i] & 0xFF;
			int t = targetBigEndian[i] & 0xFF;
			if (h != t) {
				return h < t;
			}
		}
		return false;
	}

	/**
	 * Compara un hash en formato explorador (big-endian) contra el target (big-endian).
	 */
	public static boolean esHashBigEndianMenorQueTarget(byte[] hashBigEndian, byte[] targetBigEndian) {
		for (int i = 0; i < 32; i++) {
			int h = hashBigEndian[i] & 0xFF;
			int t = targetBigEndian[i] & 0xFF;
			if (h != t) {
				return h < t;
			}
		}
		return false;
	}

}
