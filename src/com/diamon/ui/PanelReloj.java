package com.diamon.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

import com.diamon.ui.EstiloWindows.BannerEstado;
import com.diamon.ui.EstiloWindows.BotonFluent;
import com.diamon.ui.EstiloWindows.CampoTextoFluent;
import com.diamon.ui.EstiloWindows.EtiquetaPildora;
import com.diamon.ui.EstiloWindows.PanelPaginaScrollable;
import com.diamon.ui.EstiloWindows.Tarjeta;
import com.diamon.ui.EstiloWindows.TipoBoton;
import com.diamon.ui.EstiloWindows.TipoEstado;
import com.diamon.utilidad.Binario;
import com.diamon.utilidad.FechaBitcoin;

/**
 * Vista 3: Reloj Bitcoin, Tiempo Unix UTC y Analisis del Cambio Horario en Venezuela.
 * Muestra con precision historica IANA por que Bitcoin usa UTC puro y como se traduce
 * correctamente a Venezuela (UTC-04:30 antes de 2016-05-01 / UTC-04:00 despues) y cualquier pais.
 */
public class PanelReloj extends PanelPaginaScrollable {

	private static final long serialVersionUID = 1L;

	private final FechaBitcoin fechaUtil;
	private final Binario binario;
	private final Consumer<String> onMensajeBarra;
	private final Consumer<Long> onAplicarAlVerificador;

	// Conversor Timestamp -> Fecha
	private CampoTextoFluent unixDecField;
	private CampoTextoFluent unixHexBEField;
	private CampoTextoFluent unixHexLEField;

	// Conversor Fecha -> Timestamp
	private CampoTextoFluent diaField;
	private CampoTextoFluent mesField;
	private CampoTextoFluent anoField;
	private CampoTextoFluent horaField;
	private CampoTextoFluent minField;
	private CampoTextoFluent segField;
	private JComboBox<String> comboZona;

	// Salidas simultaneas
	private JLabel valUtc;
	private JLabel valCaracas;
	private JLabel valZonaElegida;
	private JLabel valSistema;
	private JLabel lblNombreZonaElegida;
	private BannerEstado bannerVenezuela;

	private long timestampActual = 0x53058b35L; // Bloque #286819 Righto

	public PanelReloj(FechaBitcoin fechaUtil, Binario binario, Consumer<String> onMensajeBarra,
			Consumer<Long> onAplicarAlVerificador) {
		super(new BorderLayout(0, 10));
		this.fechaUtil = fechaUtil;
		this.binario = binario;
		this.onMensajeBarra = onMensajeBarra;
		this.onAplicarAlVerificador = onAplicarAlVerificador;

		setOpaque(false);
		setBorder(new EmptyBorder(16, 20, 16, 20));
		construirUI();
		mostrarTimestamp(timestampActual);
	}

	private void construirUI() {
		BotonFluent btnAplicar = new BotonFluent("Usar Timestamp en Verificador", TipoBoton.PRIMARIO);
		btnAplicar.addActionListener(e -> onAplicarAlVerificador.accept(timestampActual));

		add(EstiloWindows.crearEncabezadoPagina(
				"Reloj Bitcoin (UTC) y Zonas Horarias",
				"Entiende qu\u00E9 hora guarda realmente el protocolo Bitcoin y por qu\u00E9 ocurri\u00F3 el desfase hist\u00F3rico en Venezuela.",
				btnAplicar), BorderLayout.NORTH);

		JPanel cuerpo = new JPanel(new GridBagLayout());
		cuerpo.setOpaque(false);
		GridBagConstraints gc = new GridBagConstraints();
		gc.gridx = 0;
		gc.weightx = 1.0;
		gc.fill = GridBagConstraints.HORIZONTAL;
		gc.insets = new Insets(0, 0, 10, 0);

		gc.gridy = 0;
		cuerpo.add(crearTarjetaExplicacionVenezuela(), gc);

		gc.gridy = 1;
		JPanel dosColumnas = new JPanel(new GridLayout(1, 2, 12, 0));
		dosColumnas.setOpaque(false);
		dosColumnas.add(crearTarjetaDesdeTimestamp());
		dosColumnas.add(crearTarjetaDesdeFecha());
		cuerpo.add(dosColumnas, gc);

		gc.gridy = 2;
		gc.insets = new Insets(0, 0, 0, 0);
		cuerpo.add(crearTarjetaComparativa(), gc);

		add(cuerpo, BorderLayout.CENTER);
	}

	private JPanel crearTarjetaExplicacionVenezuela() {
		Tarjeta tarjeta = new Tarjeta(
				"\u00BFQu\u00E9 hora usa realmente Bitcoin? \u2014 El Caso Hist\u00F3rico de Venezuela",
				"La cabecera de Bitcoin (bytes 68\u201371) guarda un entero Unix de 32 bits SIEMPRE en UTC (segundos desde 01/01/1970 00:00:00 UTC). Nunca guarda zona horaria.");

		JPanel contenido = new JPanel(new BorderLayout(0, 8));
		contenido.setOpaque(false);

		javax.swing.JTextArea explicacion = EstiloWindows.crearTextoMultilinea(
				"\u00BFPor qu\u00E9 antes no cuadraban las fechas en Venezuela? Porque Venezuela cambi\u00F3 su huso horario oficial el 1 de mayo de 2016 (de UTC-04:30 a UTC-04:00). Con la API antigua (java.util.Date) los bloques anteriores a mayo 2016 se desfasaban 30 minutos (1,800 s) y el Doble SHA-256 ya no coincid\u00EDa. Hoy usamos java.time + base hist\u00F3rica IANA (America/Caracas), que aplica autom\u00E1ticamente el huso exacto de cada fecha en Venezuela y en todos los pa\u00EDses.",
				EstiloWindows.FONT_LABEL, EstiloWindows.TEXTO_PRIMARIO);

		JPanel lineaTiempo = new JPanel(new GridLayout(1, 3, 10, 0));
		lineaTiempo.setOpaque(false);
		lineaTiempo.add(crearHitoHorario("Hasta 09/12/2007", "UTC-04:00",
				"Huso original de Venezuela (antes del nacimiento de Bitcoin).",
				EstiloWindows.NEUTRO_BG, EstiloWindows.NEUTRO_FG));
		lineaTiempo.add(crearHitoHorario("09/12/2007 \u2192 01/05/2016 02:29", "UTC-04:30 (-4h 30m)",
				"Bloques G\u00E9nesis #0 (2009), #170 y bloque #286819 de Righto (2014).",
				EstiloWindows.SEG_TIME_BG, EstiloWindows.SEG_TIME_FG));
		lineaTiempo.add(crearHitoHorario("Desde 01/05/2016 03:00 \u2192 Hoy", "UTC-04:00 (-4h 00m)",
				"El reloj salt\u00F3 30 min (02:29:59 \u2192 03:00:00). Bloques #840000, #900000 y #982613.",
				EstiloWindows.SEG_VER_BG, EstiloWindows.SEG_VER_FG));

		contenido.add(explicacion, BorderLayout.NORTH);
		contenido.add(lineaTiempo, BorderLayout.CENTER);
		tarjeta.add(contenido, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearHitoHorario(String periodo, String offset, String nota, java.awt.Color pillBg,
			java.awt.Color pillFg) {
		Tarjeta box = new Tarjeta(null, null, EstiloWindows.FONDO_SUTIL, EstiloWindows.BORDE_SUAVE, 8);
		box.setBorder(new EmptyBorder(8, 10, 8, 10));

		JPanel top = new JPanel(new BorderLayout(4, 3));
		top.setOpaque(false);
		JLabel lblPer = new JLabel(periodo);
		lblPer.setFont(EstiloWindows.FONT_SMALL_BOLD);
		lblPer.setForeground(EstiloWindows.TEXTO_PRIMARIO);
		EtiquetaPildora pill = new EtiquetaPildora(offset, pillBg, pillFg);
		top.add(lblPer, BorderLayout.NORTH);
		top.add(pill, BorderLayout.WEST);

		javax.swing.JTextArea lblNota = EstiloWindows.crearTextoMultilinea(nota, EstiloWindows.FONT_SMALL,
				EstiloWindows.TEXTO_SECUNDARIO);

		box.add(top, BorderLayout.NORTH);
		box.add(lblNota, BorderLayout.CENTER);
		return box;
	}

	private JPanel crearTarjetaDesdeTimestamp() {
		Tarjeta tarjeta = new Tarjeta(
				"A. Desde Timestamp Bitcoin (Unix)",
				"Introduce segundos Unix o Hex de 4 bytes (Big-Endian).");

		JPanel grid = new JPanel(new GridBagLayout());
		grid.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(4, 3, 4, 3);
		c.fill = GridBagConstraints.HORIZONTAL;

		unixDecField = new CampoTextoFluent(11, true);
		unixHexBEField = new CampoTextoFluent(10, true);
		unixHexLEField = new CampoTextoFluent(11, true);
		unixHexLEField.setEditable(false);

		BotonFluent btnDesdeDec = new BotonFluent("Convertir", TipoBoton.SECUNDARIO);
		btnDesdeDec.setFont(EstiloWindows.FONT_SMALL);
		btnDesdeDec.addActionListener(e -> {
			try {
				long ts = Long.parseUnsignedLong(unixDecField.getText().trim());
				mostrarTimestamp(ts);
			} catch (Exception ex) {
				mostrarError("Timestamp decimal inv\u00E1lido: " + ex.getMessage());
			}
		});

		BotonFluent btnDesdeHex = new BotonFluent("Convertir", TipoBoton.SECUNDARIO);
		btnDesdeHex.setFont(EstiloWindows.FONT_SMALL);
		btnDesdeHex.addActionListener(e -> {
			try {
				long ts = binario.hexadecimalDecimalOchoDigitos4Bytes(unixHexBEField.getText());
				mostrarTimestamp(ts);
			} catch (Exception ex) {
				mostrarError("Timestamp hex inv\u00E1lido: " + ex.getMessage());
			}
		});

		agregarFila3(grid, c, 0, "Unix (segundos):", unixDecField, btnDesdeDec);
		agregarFila3(grid, c, 1, "Hex Big-Endian (4B):", unixHexBEField, btnDesdeHex);

		c.gridy = 2;
		c.gridx = 0;
		c.weightx = 0.0;
		JLabel lblLE = new JLabel("Cabecera Little-Endian:");
		lblLE.setFont(EstiloWindows.FONT_LABEL_BOLD);
		grid.add(lblLE, c);
		c.gridx = 1;
		c.gridwidth = 2;
		c.weightx = 1.0;
		grid.add(unixHexLEField, c);
		c.gridwidth = 1;

		JPanel presets = new JPanel(new GridLayout(2, 2, 6, 6));
		presets.setOpaque(false);
		presets.setBorder(new EmptyBorder(6, 0, 0, 0));

		BotonFluent pAhora = new BotonFluent("Ahora (UTC)", TipoBoton.SECUNDARIO);
		BotonFluent pSalto = new BotonFluent("Salto VE (2016)", TipoBoton.SECUNDARIO);
		BotonFluent pGenesis = new BotonFluent("G\u00E9nesis #0 (2009)", TipoBoton.SECUNDARIO);
		BotonFluent pRighto = new BotonFluent("Righto #286819", TipoBoton.SECUNDARIO);
		pAhora.setFont(EstiloWindows.FONT_SMALL);
		pSalto.setFont(EstiloWindows.FONT_SMALL);
		pGenesis.setFont(EstiloWindows.FONT_SMALL);
		pRighto.setFont(EstiloWindows.FONT_SMALL);

		pAhora.addActionListener(e -> mostrarTimestamp(fechaUtil.timestampAhora()));
		pSalto.addActionListener(e -> mostrarTimestamp(1462085999L));
		pGenesis.addActionListener(e -> mostrarTimestamp(1231006505L));
		pRighto.addActionListener(e -> mostrarTimestamp(0x53058b35L));

		presets.add(pAhora);
		presets.add(pSalto);
		presets.add(pGenesis);
		presets.add(pRighto);

		c.gridy = 3;
		c.gridx = 0;
		c.gridwidth = 3;
		c.weightx = 1.0;
		grid.add(presets, c);

		tarjeta.add(grid, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearTarjetaDesdeFecha() {
		Tarjeta tarjeta = new Tarjeta(
				"B. Desde Fecha y Hora (UTC o cualquier pa\u00EDs)",
				"Convierte cualquier fecha/hora local a segundos Unix UTC de Bitcoin.");

		JPanel grid = new JPanel(new GridBagLayout());
		grid.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(3, 3, 3, 3);
		c.fill = GridBagConstraints.HORIZONTAL;

		diaField = new CampoTextoFluent(3, true);
		mesField = new CampoTextoFluent(3, true);
		anoField = new CampoTextoFluent(5, true);
		horaField = new CampoTextoFluent(3, true);
		minField = new CampoTextoFluent(3, true);
		segField = new CampoTextoFluent(3, true);

		JPanel filaFecha = new JPanel(new GridLayout(2, 3, 6, 2));
		filaFecha.setOpaque(false);
		filaFecha.add(crearMiniLabel("D\u00EDa"));
		filaFecha.add(crearMiniLabel("Mes"));
		filaFecha.add(crearMiniLabel("A\u00F1o"));
		filaFecha.add(diaField);
		filaFecha.add(mesField);
		filaFecha.add(anoField);

		JPanel filaHora = new JPanel(new GridLayout(2, 3, 6, 2));
		filaHora.setOpaque(false);
		filaHora.add(crearMiniLabel("Hora (0\u201323)"));
		filaHora.add(crearMiniLabel("Minuto"));
		filaHora.add(crearMiniLabel("Segundo"));
		filaHora.add(horaField);
		filaHora.add(minField);
		filaHora.add(segField);

		c.gridx = 0;
		c.gridy = 0;
		c.weightx = 1.0;
		grid.add(filaFecha, c);

		c.gridy = 1;
		grid.add(filaHora, c);

		comboZona = new JComboBox<>(construirZonas());
		comboZona.setFont(EstiloWindows.FONT_LABEL);
		comboZona.setPreferredSize(new Dimension(180, 28));
		comboZona.setSelectedItem("America/Caracas");
		comboZona.addActionListener(e -> actualizarSoloEtiquetas(timestampActual));

		JPanel filaZona = new JPanel(new BorderLayout(8, 0));
		filaZona.setOpaque(false);
		JLabel lblZ = new JLabel("Zona horaria:");
		lblZ.setFont(EstiloWindows.FONT_LABEL_BOLD);
		filaZona.add(lblZ, BorderLayout.WEST);
		filaZona.add(comboZona, BorderLayout.CENTER);

		c.gridy = 2;
		c.insets = new Insets(6, 3, 4, 3);
		grid.add(filaZona, c);

		JPanel filaBtns = new JPanel(new GridLayout(1, 2, 6, 0));
		filaBtns.setOpaque(false);

		BotonFluent btnCalcular = new BotonFluent("Fecha \u2192 Timestamp", TipoBoton.PRIMARIO);
		btnCalcular.setFont(EstiloWindows.FONT_SMALL_BOLD);
		btnCalcular.addActionListener(e -> calcularDesdeCamposFecha());

		BotonFluent btnProbarSalto = new BotonFluent("Probar salto VE 2016", TipoBoton.SECUNDARIO);
		btnProbarSalto.setFont(EstiloWindows.FONT_SMALL);
		btnProbarSalto.addActionListener(e -> demostrarSaltoVenezuela());

		filaBtns.add(btnCalcular);
		filaBtns.add(btnProbarSalto);

		c.gridy = 3;
		c.insets = new Insets(6, 3, 0, 3);
		grid.add(filaBtns, c);

		tarjeta.add(grid, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearTarjetaComparativa() {
		Tarjeta tarjeta = new Tarjeta(
				"Comparativa Simult\u00E1nea del Mismo Instante Unix",
				"Un mismo entero de 32 bits en la cabecera Bitcoin representa exactamente el mismo segundo en todo el planeta.");

		JPanel cuerpo = new JPanel(new BorderLayout(0, 8));
		cuerpo.setOpaque(false);

		JPanel tabla = new JPanel(new GridLayout(2, 2, 10, 8));
		tabla.setOpaque(false);

		valUtc = new JLabel("-");
		valCaracas = new JLabel("-");
		valZonaElegida = new JLabel("-");
		valSistema = new JLabel("-");
		lblNombreZonaElegida = new JLabel("Zona seleccionada");

		tabla.add(crearCajaReloj("UTC (Hora oficial del protocolo Bitcoin)", valUtc, true));
		tabla.add(crearCajaReloj("Venezuela (America/Caracas \u00B7 hist\u00F3rico IANA)", valCaracas, false));
		tabla.add(crearCajaRelojConLabel(lblNombreZonaElegida, valZonaElegida));
		tabla.add(crearCajaReloj("Zona de tu sistema (" + ZoneId.systemDefault().getId() + ")", valSistema, false));

		bannerVenezuela = new BannerEstado();

		cuerpo.add(tabla, BorderLayout.CENTER);
		cuerpo.add(bannerVenezuela, BorderLayout.SOUTH);
		tarjeta.add(cuerpo, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearCajaReloj(String titulo, JLabel valor, boolean destacado) {
		JLabel lbl = new JLabel(titulo);
		lbl.setFont(EstiloWindows.FONT_SMALL_BOLD);
		lbl.setForeground(destacado ? EstiloWindows.ACENTO_WINDOWS : EstiloWindows.TEXTO_SECUNDARIO);
		return crearCajaRelojConLabel(lbl, valor);
	}

	private JPanel crearCajaRelojConLabel(JLabel tituloLbl, JLabel valor) {
		Tarjeta box = new Tarjeta(null, null, EstiloWindows.FONDO_SUTIL, EstiloWindows.BORDE_SUAVE, 8);
		box.setBorder(new EmptyBorder(7, 11, 7, 11));
		tituloLbl.setFont(EstiloWindows.FONT_SMALL_BOLD);
		if (tituloLbl.getForeground() == null) {
			tituloLbl.setForeground(EstiloWindows.TEXTO_SECUNDARIO);
		}
		valor.setFont(EstiloWindows.FONT_MONO_BOLD);
		valor.setForeground(EstiloWindows.TEXTO_PRIMARIO);
		box.add(tituloLbl, BorderLayout.NORTH);
		box.add(valor, BorderLayout.CENTER);
		return box;
	}

	private void agregarFila3(JPanel grid, GridBagConstraints c, int fila, String label, CampoTextoFluent campo,
			BotonFluent btn) {
		c.gridy = fila;
		c.gridx = 0;
		c.weightx = 0.0;
		JLabel l = new JLabel(label);
		l.setFont(EstiloWindows.FONT_LABEL_BOLD);
		grid.add(l, c);

		c.gridx = 1;
		c.weightx = 1.0;
		grid.add(campo, c);

		c.gridx = 2;
		c.weightx = 0.0;
		grid.add(btn, c);
	}

	private JLabel crearMiniLabel(String texto) {
		JLabel l = new JLabel(texto);
		l.setFont(EstiloWindows.FONT_SMALL);
		l.setForeground(EstiloWindows.TEXTO_SECUNDARIO);
		return l;
	}

	private String[] construirZonas() {
		List<String> zonas = new ArrayList<>();
		String[] prioritarias = {
				"UTC",
				"America/Caracas",
				ZoneId.systemDefault().getId(),
				"America/Bogota",
				"America/Mexico_City",
				"America/Lima",
				"America/Santiago",
				"America/Argentina/Buenos_Aires",
				"America/New_York",
				"Europe/Madrid"
		};
		for (String p : prioritarias) {
			if (!zonas.contains(p)) {
				zonas.add(p);
			}
		}
		List<String> todas = new ArrayList<>(ZoneId.getAvailableZoneIds());
		Collections.sort(todas);
		for (String z : todas) {
			if (!zonas.contains(z)) {
				zonas.add(z);
			}
		}
		return zonas.toArray(new String[0]);
	}

	public void mostrarTimestamp(long ts) {
		this.timestampActual = ts & 0xFFFFFFFFL;
		String hexBE = Binario.uint32AHex(this.timestampActual);
		byte[] le = Binario.invertirBytes(Binario.hexToBytes(hexBE));

		unixDecField.setText(Long.toString(this.timestampActual));
		unixHexBEField.setText(hexBE);
		unixHexLEField.setText(EstiloWindows.agruparBytesHex(Binario.bytesToHex(le)));

		ZoneId zonaSel = ZoneId.of((String) comboZona.getSelectedItem());
		ZonedDateTime zdt = Instant.ofEpochSecond(this.timestampActual).atZone(zonaSel);
		diaField.setText(Integer.toString(zdt.getDayOfMonth()));
		mesField.setText(Integer.toString(zdt.getMonthValue()));
		anoField.setText(Integer.toString(zdt.getYear()));
		horaField.setText(Integer.toString(zdt.getHour()));
		minField.setText(Integer.toString(zdt.getMinute()));
		segField.setText(Integer.toString(zdt.getSecond()));

		actualizarSoloEtiquetas(this.timestampActual);
	}

	private void actualizarSoloEtiquetas(long ts) {
		ZoneId zonaSel = ZoneId.of((String) comboZona.getSelectedItem());
		lblNombreZonaElegida.setText("Zona seleccionada (" + zonaSel.getId() + ")");

		valUtc.setText(fechaUtil.formatearUtc(ts));
		valCaracas.setText(fechaUtil.formatearZona(ts, FechaBitcoin.ZONA_CARACAS));
		valZonaElegida.setText(fechaUtil.formatearZona(ts, zonaSel));
		valSistema.setText(fechaUtil.formatearZona(ts, ZoneId.systemDefault()));

		ZonedDateTime ve = Instant.ofEpochSecond(ts).atZone(FechaBitcoin.ZONA_CARACAS);
		String offsetVe = ve.getOffset().getId();
		if ("-04:30".equals(offsetVe)) {
			bannerVenezuela.setEstado(TipoEstado.WARN,
					"Periodo hist\u00F3rico en Venezuela: UTC-04:30 (media hora menos)",
					"Esta fecha cae entre el 09/12/2007 y el 01/05/2016 06:59:59 UTC. Java aplica UTC-04:30 autom\u00E1ticamente sin restar 30 min a mano.");
		} else {
			bannerVenezuela.setEstado(TipoEstado.INFO,
					"Periodo horario en Venezuela: UTC" + offsetVe,
					"En esta fecha Venezuela usa UTC" + offsetVe + ". En la cabecera de Bitcoin siempre se serializa el entero Unix UTC (" + ts + ").");
		}
	}

	private void calcularDesdeCamposFecha() {
		try {
			int d = Integer.parseInt(diaField.getText().trim());
			int m = Integer.parseInt(mesField.getText().trim());
			int a = Integer.parseInt(anoField.getText().trim());
			int h = Integer.parseInt(horaField.getText().trim());
			int min = Integer.parseInt(minField.getText().trim());
			int s = Integer.parseInt(segField.getText().trim());
			ZoneId zona = ZoneId.of((String) comboZona.getSelectedItem());
			long ts = fechaUtil.fechaLocalATimestamp(d, m, a, h, min, s, zona);
			mostrarTimestamp(ts);
			onMensajeBarra.accept("Fecha convertida a Unix UTC: " + ts + " (0x" + Binario.uint32AHex(ts) + ").");
		} catch (Exception ex) {
			mostrarError("Fecha/hora inv\u00E1lida: " + ex.getMessage());
		}
	}

	private void demostrarSaltoVenezuela() {
		long antes = fechaUtil.fechaLocalATimestamp(1, 5, 2016, 2, 29, 59, FechaBitcoin.ZONA_CARACAS);
		long despues = fechaUtil.fechaLocalATimestamp(1, 5, 2016, 3, 0, 0, FechaBitcoin.ZONA_CARACAS);
		comboZona.setSelectedItem("America/Caracas");
		mostrarTimestamp(antes);
		bannerVenezuela.setEstado(TipoEstado.OK,
				"Demostraci\u00F3n del salto de Venezuela (01/05/2016): diferencia real = " + (despues - antes) + " segundo",
				"02:29:59 (-04:30) = " + antes + " UTC (06:59:59)  ->  03:00:00 (-04:00) = " + despues + " UTC (07:00:00). UTC nunca salt\u00F3; solo el reloj local adelant\u00F3 30 min.");
		onMensajeBarra.accept("Demostraci\u00F3n horaria de Venezuela: 1462085999 -> 1462086000 (1 segundo real).");
	}

	private void mostrarError(String msg) {
		bannerVenezuela.setEstado(TipoEstado.ERROR, "Error de conversi\u00F3n", msg);
		onMensajeBarra.accept(msg);
	}

}
