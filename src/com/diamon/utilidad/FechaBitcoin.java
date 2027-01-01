package com.diamon.utilidad;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Utilidad de fechas y marcas de tiempo (Unix Epoch en UTC) para cabeceras de bloques Bitcoin.
 * Integra la funcionalidad del proyecto Fecha-Bitcoin corrigiendo los problemas de zona horaria,
 * truncado de digitos, desbordamiento de int y API obsoleta java.util.Date.
 */
public class FechaBitcoin {

	public static final ZoneId ZONA_UTC = ZoneOffset.UTC;
	public static final ZoneId ZONA_CARACAS = ZoneId.of("America/Caracas");

	private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	public FechaBitcoin() {
	}

	/**
	 * Convierte una fecha/hora en UTC a timestamp Unix en segundos (uint32 en Bitcoin).
	 */
	public long fechaUtcATimestamp(int dia, int mes, int ano, int hora, int minutos, int segundos) {
		return LocalDateTime.of(ano, mes, dia, hora, minutos, segundos).toEpochSecond(ZoneOffset.UTC);
	}

	/**
	 * Convierte una fecha/hora local de la zona indicada a timestamp Unix en segundos (UTC).
	 * Usa la base de datos IANA de la JVM, por lo que cambios historicos como America/Caracas
	 * (UTC-4:30 antes de 2016-05-01 y UTC-4:00 despues) se manejan automaticamente.
	 */
	public long fechaLocalATimestamp(int dia, int mes, int ano, int hora, int minutos, int segundos, ZoneId zona) {
		LocalDateTime local = LocalDateTime.of(ano, mes, dia, hora, minutos, segundos);
		ZonedDateTime zdt = local.atZone(zona);
		return zdt.toEpochSecond();
	}

	/**
	 * Devuelve el timestamp Unix actual en segundos (UTC).
	 */
	public long timestampAhora() {
		return Instant.now().getEpochSecond();
	}

	/**
	 * Formatea un timestamp Unix (en segundos) como fecha/hora en UTC.
	 */
	public String formatearUtc(long timestampSegundos) {
		return formatearZona(timestampSegundos, ZONA_UTC);
	}

	/**
	 * Formatea un timestamp Unix (en segundos) en la zona horaria indicada incluyendo su offset.
	 */
	public String formatearZona(long timestampSegundos, ZoneId zona) {
		ZonedDateTime zdt = Instant.ofEpochSecond(timestampSegundos).atZone(zona);
		String offset = zdt.getOffset().getId();
		if ("Z".equals(offset)) {
			return zdt.format(FORMATO_FECHA) + " UTC";
		}
		return zdt.format(FORMATO_FECHA) + " (" + zona.getId() + " UTC" + offset + ")";
	}

	/**
	 * Alias compatible: interpreta la fecha/hora recibida como UTC y devuelve segundos Unix.
	 */
	public long getTiempoMaster(int dia, int mes, int ano, int hora, int minutos, int segundos) {
		return fechaUtcATimestamp(dia, mes, ano, hora, minutos, segundos);
	}

	/**
	 * Alias compatible: si todos los campos son 0 devuelve el timestamp UTC actual;
	 * de lo contrario convierte la fecha/hora recibida en UTC.
	 */
	public long getTiempoMasterNuevo(int dia, int mes, int ano, int hora, int minutos, int segundos) {
		if (dia == 0 && mes == 0 && ano == 0 && hora == 0 && minutos == 0 && segundos == 0) {
			return timestampAhora();
		}
		return fechaUtcATimestamp(dia, mes, ano, hora, minutos, segundos);
	}

}
