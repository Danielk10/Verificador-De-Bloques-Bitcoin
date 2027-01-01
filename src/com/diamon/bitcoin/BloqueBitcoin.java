package com.diamon.bitcoin;

import com.diamon.utilidad.Binario;

/**
 * Representa los 6 campos de la cabecera de un bloque Bitcoin (80 bytes)
 * junto con metadatos opcionales para verificacion y pruebas.
 */
public class BloqueBitcoin {

	public final String nombre;
	public final int altura;
	public final long version;
	public final String hashBloqueAnterior;
	public final String merkleRoot;
	public final long marcaDeTiempo;
	public final long bits;
	public final long nonce;
	public final String hashEsperado;

	public BloqueBitcoin(String nombre, int altura, long version, String hashBloqueAnterior, String merkleRoot,
			long marcaDeTiempo, long bits, long nonce, String hashEsperado) {
		this.nombre = nombre;
		this.altura = altura;
		this.version = version;
		this.hashBloqueAnterior = hashBloqueAnterior;
		this.merkleRoot = merkleRoot;
		this.marcaDeTiempo = marcaDeTiempo;
		this.bits = bits;
		this.nonce = nonce;
		this.hashEsperado = hashEsperado;
	}

	public String getVersionHex() {
		return Binario.uint32AHex(version);
	}

	public String getMarcaDeTiempoHex() {
		return Binario.uint32AHex(marcaDeTiempo);
	}

	public String getBitsHex() {
		return Binario.uint32AHex(bits);
	}

	public String getNonceHex() {
		return Binario.uint32AHex(nonce);
	}

	@Override
	public String toString() {
		return nombre;
	}

}
