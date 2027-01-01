package com.diamon.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextPane;
import javax.swing.border.EmptyBorder;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import com.diamon.bitcoin.BloqueBitcoin;
import com.diamon.bitcoin.ValidacionBloques;
import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin;
import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin.ResultadoVerificacion;
import com.diamon.ui.EstiloWindows.BannerEstado;
import com.diamon.ui.EstiloWindows.BotonAyuda;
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
 * Vista 1: Verificador y Anatomia de la Cabecera de 80 Bytes.
 * Muestra Big-Endian vs Little-Endian, los 80 bytes coloreados al estilo del blog de Righto,
 * el doble SHA-256 paso a paso y la verificacion de la Prueba de Trabajo (Hash < Target).
 */
public class PanelVerificador extends PanelPaginaScrollable {

	private static final long serialVersionUID = 1L;

	private final CifradoSha256ProtocoloBitcoin cifrado;
	private final FechaBitcoin fechaUtil;
	private final Consumer<String> onMensajeBarra;
	private final Consumer<BloqueBitcoin> onBloqueActualizado;
	private final Consumer<Long> onAbrirRelojConTimestamp;

	private JComboBox<BloqueBitcoin> comboBloques;
	private BloqueBitcoin bloqueReferencia;

	// Campos editables (formato Big-Endian / explorador)
	private CampoTextoFluent versionField;
	private CampoTextoFluent prevBlockField;
	private CampoTextoFluent merkleRootField;
	private CampoTextoFluent timeField;
	private CampoTextoFluent bitsField;
	private CampoTextoFluent nonceField;

	// Previsualizacion Little-Endian e info academica inline
	private JLabel lblVersionInfo;
	private JLabel lblPrevLE;
	private JLabel lblMerkleLE;
	private JLabel lblTimeInfo;
	private JLabel lblBitsInfo;
	private JLabel lblNonceInfo;

	// Cuadro de ayuda contextual interactiva (se actualiza al pulsar "?")
	private BannerEstado panelAyudaContextual;

	// Inspector visual de los 80 bytes (estilo Righto)
	private JTextPane pane80Bytes;
	private String ultimaCabecera80Hex = "";

	// Pipeline Doble SHA-256 y PoW
	private CampoTextoFluent sha1Field;
	private CampoTextoFluent sha2LEField;
	private CampoTextoFluent hashFinalField;
	private CampoTextoFluent targetField;
	private JLabel lblFormulaTarget;
	private BannerEstado bannerVeredicto;

	public PanelVerificador(CifradoSha256ProtocoloBitcoin cifrado, FechaBitcoin fechaUtil,
			Consumer<String> onMensajeBarra, Consumer<BloqueBitcoin> onBloqueActualizado,
			Consumer<Long> onAbrirRelojConTimestamp) {
		super(new BorderLayout(0, 10));
		this.cifrado = cifrado;
		this.fechaUtil = fechaUtil;
		this.onMensajeBarra = onMensajeBarra;
		this.onBloqueActualizado = onBloqueActualizado;
		this.onAbrirRelojConTimestamp = onAbrirRelojConTimestamp;

		setOpaque(false);
		setBorder(new EmptyBorder(16, 20, 16, 20));

		construirUI();
	}

	private void construirUI() {
		// Barra superior con selector de bloques reales
		JPanel controlesTop = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		controlesTop.setOpaque(false);

		comboBloques = new JComboBox<>(ValidacionBloques.BLOQUES_REALES);
		comboBloques.setFont(EstiloWindows.FONT_LABEL);
		comboBloques.setPreferredSize(new Dimension(245, 30));
		comboBloques.setSelectedIndex(2); // #286819 Righto
		comboBloques.addActionListener(e -> {
			BloqueBitcoin sel = (BloqueBitcoin) comboBloques.getSelectedItem();
			if (sel != null) {
				cargarBloque(sel, true);
			}
		});

		BotonFluent btnVerificar = new BotonFluent("Verificar Bloque", TipoBoton.PRIMARIO);
		btnVerificar.addActionListener(e -> verificarActual());

		controlesTop.add(comboBloques);
		controlesTop.add(btnVerificar);

		add(EstiloWindows.crearEncabezadoPagina(
				"Verificador y Anatom\u00EDa de 80 Bytes",
				"Explora cada campo real del protocolo Bitcoin, su conversi\u00F3n Big-Endian \u2194 Little-Endian y el Doble SHA-256.",
				controlesTop), BorderLayout.NORTH);

		// Cuerpo vertical de tarjetas
		JPanel contenido = new JPanel(new GridBagLayout());
		contenido.setOpaque(false);
		GridBagConstraints gc = new GridBagConstraints();
		gc.gridx = 0;
		gc.weightx = 1.0;
		gc.fill = GridBagConstraints.HORIZONTAL;
		gc.insets = new Insets(0, 0, 10, 0);

		gc.gridy = 0;
		contenido.add(crearTarjetaCampos(), gc);

		gc.gridy = 1;
		contenido.add(crearTarjeta80Bytes(), gc);

		gc.gridy = 2;
		gc.insets = new Insets(0, 0, 0, 0);
		contenido.add(crearTarjetaDobleSha(), gc);

		add(contenido, BorderLayout.CENTER);
	}

	private JPanel crearTarjetaCampos() {
		Tarjeta tarjeta = new Tarjeta(
				"1. Los 6 Campos de la Cabecera del Bloque",
				"Los exploradores muestran valores en Big-Endian (legible), pero Bitcoin los serializa en Little-Endian. Pulsa (?) para ver qu\u00E9 significa cada campo.");

		JPanel cuerpo = new JPanel(new BorderLayout(0, 8));
		cuerpo.setOpaque(false);

		// Cuatro campos de 4 bytes en cuadricula compacta 2x2
		versionField = new CampoTextoFluent(9, true);
		timeField = new CampoTextoFluent(9, true);
		bitsField = new CampoTextoFluent(9, true);
		nonceField = new CampoTextoFluent(9, true);

		lblVersionInfo = crearLabelInfo();
		lblTimeInfo = crearLabelInfo();
		lblBitsInfo = crearLabelInfo();
		lblNonceInfo = crearLabelInfo();

		BotonFluent btnIrReloj = new BotonFluent("Reloj", TipoBoton.SECUNDARIO);
		btnIrReloj.setFont(EstiloWindows.FONT_SMALL);
		btnIrReloj.setPreferredSize(new Dimension(56, 26));
		btnIrReloj.addActionListener(e -> {
			try {
				long ts = cifrado.getBinario().hexadecimalDecimalOchoDigitos4Bytes(timeField.getText());
				onAbrirRelojConTimestamp.accept(ts);
			} catch (Exception ex) {
				onAbrirRelojConTimestamp.accept(fechaUtil.timestampAhora());
			}
		});

		JPanel grid4B = new JPanel(new GridLayout(2, 2, 10, 8));
		grid4B.setOpaque(false);

		grid4B.add(crearCelda4Bytes(
				"Versi\u00F3n (4B)", EstiloWindows.SEG_VER_BG, EstiloWindows.SEG_VER_FG,
				versionField, lblVersionInfo, null,
				"Versi\u00F3n del Protocolo (Bytes 0\u20133, Little-Endian)",
				"Indica qu\u00E9 reglas de consenso soporta el bloque. En 2009 era 1, en 2014 era 2 (bloque de Righto), y hoy usa bits de se\u00F1alizaci\u00F3n BIP9/AsicBoost (ej. 0x20010000)."));

		grid4B.add(crearCelda4Bytes(
				"Tiempo Unix (4B)", EstiloWindows.SEG_TIME_BG, EstiloWindows.SEG_TIME_FG,
				timeField, lblTimeInfo, btnIrReloj,
				"Marca de Tiempo / Timestamp (Bytes 68\u201371, Little-Endian)",
				"Segundos Unix en UTC desde 1970-01-01 00:00:00 UTC. Bitcoin nunca guarda zona horaria; en Venezuela corresponde UTC-04:30 antes de 2016-05-01 y UTC-04:00 despu\u00E9s."));

		grid4B.add(crearCelda4Bytes(
				"Bits / nBits (4B)", EstiloWindows.SEG_BITS_BG, EstiloWindows.SEG_BITS_FG,
				bitsField, lblBitsInfo, null,
				"Bits / Dificultad Compacta (Bytes 72\u201375, Little-Endian)",
				"Codifica en 4 bytes el objetivo (Target) de 256 bits que el hash debe vencer: Target = mantisa \u00D7 2^(8 \u00D7 (exponente - 3))."));

		grid4B.add(crearCelda4Bytes(
				"Nonce (4B)", EstiloWindows.SEG_NONCE_BG, EstiloWindows.SEG_NONCE_FG,
				nonceField, lblNonceInfo, null,
				"Nonce \u2014 Number Used Once (Bytes 76\u201379, Little-Endian)",
				"Entero sin signo de 32 bits (0 a 4,294,967,295) que el minero var\u00EDa para obtener un Doble SHA-256 menor que el Target. Al agotarse, cambia extraNonce (Merkle Root) o Timestamp."));

		// Dos campos de 32 bytes (ancho completo)
		prevBlockField = new CampoTextoFluent(40, true);
		merkleRootField = new CampoTextoFluent(40, true);
		lblPrevLE = crearLabelInfoMono();
		lblMerkleLE = crearLabelInfoMono();

		JPanel grid32B = new JPanel(new GridBagLayout());
		grid32B.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(4, 2, 2, 2);
		c.fill = GridBagConstraints.HORIZONTAL;
		c.anchor = GridBagConstraints.WEST;

		agregarFila32Bytes(grid32B, c, 0, "Bloque Ant. (32B)", EstiloWindows.SEG_PREV_BG, EstiloWindows.SEG_PREV_FG,
				prevBlockField, lblPrevLE,
				"Hash del Bloque Anterior (Bytes 4\u201335, Little-Endian)",
				"Enlaza criptogr\u00E1ficamente este bloque con el anterior. En exploradores empieza por ceros (Big-Endian), pero dentro de los 80 bytes se invierte byte a byte (Little-Endian).");

		agregarFila32Bytes(grid32B, c, 2, "Merkle Root (32B)", EstiloWindows.SEG_MERKLE_BG, EstiloWindows.SEG_MERKLE_FG,
				merkleRootField, lblMerkleLE,
				"Ra\u00EDz de Merkle (Bytes 36\u201367, Little-Endian)",
				"Resumen criptogr\u00E1fico en \u00E1rbol binario (Doble SHA-256) de todas las transacciones del bloque. Alterar un solo bit de cualquier transacci\u00F3n cambia todo el Merkle Root.");

		// Cuadro de ayuda contextual interactiva
		panelAyudaContextual = new BannerEstado();
		panelAyudaContextual.setEstado(
				TipoEstado.INFO,
				"Ayuda interactiva: Big-Endian vs Little-Endian",
				"Pulsa cualquier bot\u00F3n (?) para ver la definici\u00F3n exacta de ese campo seg\u00FAn el protocolo Bitcoin y el blog de Ken Shirriff (righto.com).");

		cuerpo.add(grid4B, BorderLayout.NORTH);
		cuerpo.add(grid32B, BorderLayout.CENTER);
		cuerpo.add(panelAyudaContextual, BorderLayout.SOUTH);
		tarjeta.add(cuerpo, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearCelda4Bytes(String nombre, Color bg, Color fg, CampoTextoFluent campo, JLabel infoLbl,
			BotonFluent extra, String tituloAyuda, String textoAyuda) {
		Tarjeta celda = new Tarjeta(null, null, EstiloWindows.FONDO_SUTIL, EstiloWindows.BORDE_SUAVE, 8);
		celda.setBorder(new EmptyBorder(7, 10, 7, 10));

		JPanel top = new JPanel(new BorderLayout(6, 0));
		top.setOpaque(false);

		JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
		izq.setOpaque(false);
		BotonAyuda btn = new BotonAyuda("Ver explicaci\u00F3n de " + nombre);
		btn.addActionListener(e -> panelAyudaContextual.setEstado(TipoEstado.INFO, tituloAyuda, textoAyuda));
		izq.add(btn);
		izq.add(new EtiquetaPildora(nombre, bg, fg));

		JPanel der = new JPanel(new BorderLayout(5, 0));
		der.setOpaque(false);
		campo.setPreferredSize(new Dimension(102, 28));
		der.add(campo, BorderLayout.CENTER);
		if (extra != null) {
			der.add(extra, BorderLayout.EAST);
		}

		top.add(izq, BorderLayout.WEST);
		top.add(der, BorderLayout.CENTER);

		infoLbl.setBorder(new EmptyBorder(3, 2, 0, 0));
		celda.add(top, BorderLayout.NORTH);
		celda.add(infoLbl, BorderLayout.CENTER);
		return celda;
	}

	private void agregarFila32Bytes(JPanel grid, GridBagConstraints c, int filaInicio, String nombre,
			Color badgeBg, Color badgeFg, CampoTextoFluent campo, JLabel leLbl,
			String tituloAyuda, String textoAyuda) {
		JPanel etiquetaPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
		etiquetaPanel.setOpaque(false);
		etiquetaPanel.setPreferredSize(new Dimension(156, 26));
		BotonAyuda btn = new BotonAyuda("Ver explicaci\u00F3n de " + nombre);
		btn.addActionListener(e -> panelAyudaContextual.setEstado(TipoEstado.INFO, tituloAyuda, textoAyuda));
		etiquetaPanel.add(btn);
		etiquetaPanel.add(new EtiquetaPildora(nombre, badgeBg, badgeFg));

		c.gridy = filaInicio;
		c.gridx = 0;
		c.weightx = 0.0;
		grid.add(etiquetaPanel, c);

		c.gridx = 1;
		c.weightx = 1.0;
		grid.add(campo, c);

		c.gridy = filaInicio + 1;
		c.gridx = 1;
		c.weightx = 1.0;
		c.insets = new Insets(0, 6, 4, 2);
		grid.add(leLbl, c);
		c.insets = new Insets(4, 2, 2, 2);
	}

	private JPanel crearTarjeta80Bytes() {
		Tarjeta tarjeta = new Tarjeta(
				"2. Cabecera Cruda Serializada \u2014 80 Bytes Exactos (Little-Endian)",
				"Secuencia binaria exacta de 80 bytes (160 caracteres hex) que Bitcoin pasa a SHA-256, coloreada por campo al estilo del blog de Righto.");

		JPanel cuerpo = new JPanel(new BorderLayout(0, 8));
		cuerpo.setOpaque(false);

		JPanel leyendaBar = new JPanel(new BorderLayout(8, 0));
		leyendaBar.setOpaque(false);

		JPanel pills = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
		pills.setOpaque(false);
		pills.add(new EtiquetaPildora("0\u20133: Versi\u00F3n (4B)", EstiloWindows.SEG_VER_BG, EstiloWindows.SEG_VER_FG));
		pills.add(new EtiquetaPildora("4\u201335: Bloque Ant. (32B)", EstiloWindows.SEG_PREV_BG, EstiloWindows.SEG_PREV_FG));
		pills.add(new EtiquetaPildora("36\u201367: Merkle Root (32B)", EstiloWindows.SEG_MERKLE_BG, EstiloWindows.SEG_MERKLE_FG));
		pills.add(new EtiquetaPildora("68\u201371: Tiempo (4B)", EstiloWindows.SEG_TIME_BG, EstiloWindows.SEG_TIME_FG));
		pills.add(new EtiquetaPildora("72\u201375: Bits (4B)", EstiloWindows.SEG_BITS_BG, EstiloWindows.SEG_BITS_FG));
		pills.add(new EtiquetaPildora("76\u201379: Nonce (4B)", EstiloWindows.SEG_NONCE_BG, EstiloWindows.SEG_NONCE_FG));

		BotonFluent btnCopiar80 = new BotonFluent("Copiar 80B Hex", TipoBoton.SECUNDARIO);
		btnCopiar80.setFont(EstiloWindows.FONT_SMALL);
		btnCopiar80.setPreferredSize(new Dimension(112, 26));
		btnCopiar80.addActionListener(e -> {
			EstiloWindows.copiarAlPortapapeles(ultimaCabecera80Hex);
			onMensajeBarra.accept("Cabecera cruda de 80 bytes (160 caracteres hex) copiada al portapapeles.");
		});

		leyendaBar.add(pills, BorderLayout.CENTER);
		leyendaBar.add(btnCopiar80, BorderLayout.EAST);

		pane80Bytes = new JTextPane();
		pane80Bytes.setEditable(false);
		pane80Bytes.setFont(EstiloWindows.FONT_MONO);
		pane80Bytes.setBackground(EstiloWindows.FONDO_SUTIL);
		pane80Bytes.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(EstiloWindows.BORDE_SUAVE, 1, true),
				new EmptyBorder(8, 10, 8, 10)));

		cuerpo.add(leyendaBar, BorderLayout.NORTH);
		cuerpo.add(pane80Bytes, BorderLayout.CENTER);
		tarjeta.add(cuerpo, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearTarjetaDobleSha() {
		Tarjeta tarjeta = new Tarjeta(
				"3. Pipeline Doble SHA-256 y Prueba de Trabajo (Proof of Work)",
				"Bitcoin ejecuta SHA256(SHA256(cabecera_80B)), invierte el resultado a Big-Endian y comprueba que Hash < Target.");

		JPanel grid = new JPanel(new GridBagLayout());
		grid.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(3, 3, 3, 3);
		c.fill = GridBagConstraints.HORIZONTAL;

		sha1Field = crearCampoResultado(false);
		sha2LEField = crearCampoResultado(false);
		hashFinalField = crearCampoResultado(true);
		targetField = crearCampoResultado(false);

		agregarFilaHash(grid, c, 0, "Paso A \u00B7 SHA-256 #1 (intermedio):", sha1Field);
		agregarFilaHash(grid, c, 1, "Paso B \u00B7 SHA-256 #2 (Little-Endian):", sha2LEField);
		agregarFilaHash(grid, c, 2, "Paso C \u00B7 Hash Final (Big-Endian):", hashFinalField);
		agregarFilaHash(grid, c, 3, "Objetivo \u00B7 Target (desde nBits):", targetField);

		lblFormulaTarget = crearLabelInfoMono();
		c.gridx = 1;
		c.gridy = 4;
		c.gridwidth = 2;
		c.weightx = 1.0;
		c.insets = new Insets(0, 6, 6, 3);
		grid.add(lblFormulaTarget, c);

		bannerVeredicto = new BannerEstado();
		c.gridx = 0;
		c.gridy = 5;
		c.gridwidth = 3;
		c.weightx = 1.0;
		c.insets = new Insets(4, 3, 2, 3);
		grid.add(bannerVeredicto, c);

		tarjeta.add(grid, BorderLayout.CENTER);
		return tarjeta;
	}

	private CampoTextoFluent crearCampoResultado(boolean negrita) {
		CampoTextoFluent f = new CampoTextoFluent(40, true);
		f.setEditable(false);
		if (negrita) {
			f.setFont(EstiloWindows.FONT_MONO_BOLD);
		}
		return f;
	}

	private void agregarFilaHash(JPanel grid, GridBagConstraints c, int fila, String etiqueta, CampoTextoFluent campo) {
		c.gridwidth = 1;
		c.gridy = fila;
		c.gridx = 0;
		c.weightx = 0.0;
		JLabel lbl = new JLabel(etiqueta);
		lbl.setFont(EstiloWindows.FONT_LABEL_BOLD);
		lbl.setForeground(EstiloWindows.TEXTO_PRIMARIO);
		lbl.setPreferredSize(new Dimension(212, 26));
		grid.add(lbl, c);

		c.gridx = 1;
		c.weightx = 1.0;
		grid.add(campo, c);

		BotonFluent btnCopiar = new BotonFluent("Copiar", TipoBoton.SECUNDARIO);
		btnCopiar.setFont(EstiloWindows.FONT_SMALL);
		btnCopiar.setPreferredSize(new Dimension(68, 26));
		btnCopiar.addActionListener(e -> {
			EstiloWindows.copiarAlPortapapeles(campo.getText());
			onMensajeBarra.accept("Copiado al portapapeles: " + etiqueta);
		});
		c.gridx = 2;
		c.weightx = 0.0;
		grid.add(btnCopiar, c);
	}

	private JLabel crearLabelInfo() {
		JLabel l = new JLabel("-");
		l.setFont(EstiloWindows.FONT_SMALL);
		l.setForeground(EstiloWindows.TEXTO_SECUNDARIO);
		return l;
	}

	private JLabel crearLabelInfoMono() {
		JLabel l = new JLabel("-");
		l.setFont(EstiloWindows.FONT_MONO_SMALL);
		l.setForeground(EstiloWindows.TEXTO_SECUNDARIO);
		return l;
	}

	public void cargarBloque(BloqueBitcoin bloque, boolean verificarAhora) {
		this.bloqueReferencia = bloque;
		versionField.setText(bloque.getVersionHex());
		prevBlockField.setText(bloque.hashBloqueAnterior);
		merkleRootField.setText(bloque.merkleRoot);
		timeField.setText(bloque.getMarcaDeTiempoHex());
		bitsField.setText(bloque.getBitsHex());
		nonceField.setText(bloque.getNonceHex());

		if (verificarAhora) {
			verificarActual();
		}
		onBloqueActualizado.accept(bloque);
	}

	public void aplicarTimestampDesdeReloj(long timestampSegundos) {
		timeField.setText(Binario.uint32AHex(timestampSegundos));
		verificarActual();
		onMensajeBarra.accept("Timestamp actualizado a " + timestampSegundos + " (0x" + Binario.uint32AHex(timestampSegundos) + ").");
	}

	public void aplicarNonceDesdeMinador(long nonce) {
		nonceField.setText(Binario.uint32AHex(nonce));
		verificarActual();
	}

	public BloqueBitcoin construirBloqueDesdeFormulario() {
		Binario b = cifrado.getBinario();
		long version = b.hexadecimalDecimalOchoDigitos4Bytes(versionField.getText());
		long time = b.hexadecimalDecimalOchoDigitos4Bytes(timeField.getText());
		long bits = b.hexadecimalDecimalOchoDigitos4Bytes(bitsField.getText());
		long nonce = b.hexadecimalDecimalOchoDigitos4Bytes(nonceField.getText());
		String prev = Binario.limpiarHex(prevBlockField.getText());
		String merkle = Binario.limpiarHex(merkleRootField.getText());

		String nombre = (bloqueReferencia != null) ? bloqueReferencia.nombre : "Cabecera personalizada";
		int altura = (bloqueReferencia != null) ? bloqueReferencia.altura : -1;
		String esperado = (bloqueReferencia != null) ? bloqueReferencia.hashEsperado : "";
		return new BloqueBitcoin(nombre, altura, version, prev, merkle, time, bits, nonce, esperado);
	}

	public void verificarActual() {
		try {
			Binario b = cifrado.getBinario();
			long version = b.hexadecimalDecimalOchoDigitos4Bytes(versionField.getText());
			long time = b.hexadecimalDecimalOchoDigitos4Bytes(timeField.getText());
			long bits = b.hexadecimalDecimalOchoDigitos4Bytes(bitsField.getText());
			long nonce = b.hexadecimalDecimalOchoDigitos4Bytes(nonceField.getText());

			ResultadoVerificacion res = cifrado.inspeccionarCabecera(
					version, prevBlockField.getText(), merkleRootField.getText(), time, bits, nonce);

			lblVersionInfo.setText(String.format("Decimal: %,d   \u00B7   Little-Endian: %s",
					res.version, EstiloWindows.agruparBytesHex(res.versionHexLE)));
			String veShort = fechaUtil.formatearZona(res.marcaDeTiempo, FechaBitcoin.ZONA_CARACAS)
					.replace("America/Caracas ", "");
			lblTimeInfo.setText(String.format("%s  \u00B7  VE: %s  \u00B7  LE: %s",
					fechaUtil.formatearUtc(res.marcaDeTiempo),
					veShort.substring(11),
					EstiloWindows.agruparBytesHex(res.timeHexLE)));
			lblBitsInfo.setText(String.format("Exp: 0x%02x (%d)  \u00B7  Mantisa: 0x%06x  \u00B7  LE: %s",
					res.exponenteBits, res.exponenteBits, res.mantisaBits,
					EstiloWindows.agruparBytesHex(res.bitsHexLE)));
			lblNonceInfo.setText(String.format("Decimal: %,d   \u00B7   Little-Endian: %s",
					res.nonce, EstiloWindows.agruparBytesHex(res.nonceHexLE)));

			lblPrevLE.setText("Little-Endian (bytes 4\u201335):  " + res.prevBlockHexLE);
			lblMerkleLE.setText("Little-Endian (bytes 36\u201367): " + res.merkleRootHexLE);

			ultimaCabecera80Hex = res.getCabeceraHex();
			pintarCabecera80Bytes(res);

			String hashHex = res.getHashFinalBEHex();
			sha1Field.setText(res.getPrimerSha256Hex());
			sha2LEField.setText(res.getSegundoSha256LEHex());
			hashFinalField.setText(hashHex);
			targetField.setText(res.getTargetBEHex());

			lblFormulaTarget.setText(String.format(
					"Target = 0x%06x \u00D7 2^(8 \u00D7 (%d - 3)) = 0x%06x \u00D7 2^%d  (%d ceros hex iniciales)",
					res.mantisaBits, res.exponenteBits, res.mantisaBits, 8 * (res.exponenteBits - 3),
					res.cerosHexIniciales));

			boolean coincideReal = bloqueReferencia != null && bloqueReferencia.hashEsperado != null
					&& !bloqueReferencia.hashEsperado.isEmpty()
					&& hashHex.equalsIgnoreCase(bloqueReferencia.hashEsperado);

			if (res.cumpleDificultad) {
				String extra = coincideReal
						? "Coincide bit a bit con el hash oficial del bloque " + bloqueReferencia.nombre + "."
						: "Prueba de trabajo v\u00E1lida: el valor num\u00E9rico del hash es estrictamente menor que el Target.";
				bannerVeredicto.setEstado(TipoEstado.OK,
						"BLOQUE V\u00C1LIDO \u2014 Hash < Target (" + res.cerosHexIniciales + " ceros hex iniciales)",
						extra);
			} else {
				bannerVeredicto.setEstado(TipoEstado.ERROR,
						"NO CUMPLE LA DIFICULTAD \u2014 Hash >= Target",
						"El Doble SHA-256 es correcto, pero este Nonce no produce un hash por debajo del Target. Prueba en el Laboratorio de Minado.");
			}

			onBloqueActualizado.accept(construirBloqueDesdeFormulario());
			onMensajeBarra.accept("Cabecera de 80 bytes verificada (" + (res.cumpleDificultad ? "V\u00C1LIDO" : "Hash >= Target") + ").");
		} catch (Exception ex) {
			bannerVeredicto.setEstado(TipoEstado.ERROR, "Error en los datos de la cabecera", ex.getMessage());
			onMensajeBarra.accept("Error al verificar: " + ex.getMessage());
		}
	}

	private void pintarCabecera80Bytes(ResultadoVerificacion res) {
		StyledDocument doc = pane80Bytes.getStyledDocument();
		try {
			doc.remove(0, doc.getLength());
			agregarSegmento(doc, EstiloWindows.agruparBytesHex(res.versionHexLE), EstiloWindows.SEG_VER_BG, EstiloWindows.SEG_VER_FG);
			agregarSeparador(doc, "  ");
			agregarSegmento(doc, EstiloWindows.agruparBytesHex(res.prevBlockHexLE), EstiloWindows.SEG_PREV_BG, EstiloWindows.SEG_PREV_FG);
			agregarSeparador(doc, "  ");
			agregarSegmento(doc, EstiloWindows.agruparBytesHex(res.merkleRootHexLE), EstiloWindows.SEG_MERKLE_BG, EstiloWindows.SEG_MERKLE_FG);
			agregarSeparador(doc, "  ");
			agregarSegmento(doc, EstiloWindows.agruparBytesHex(res.timeHexLE), EstiloWindows.SEG_TIME_BG, EstiloWindows.SEG_TIME_FG);
			agregarSeparador(doc, "  ");
			agregarSegmento(doc, EstiloWindows.agruparBytesHex(res.bitsHexLE), EstiloWindows.SEG_BITS_BG, EstiloWindows.SEG_BITS_FG);
			agregarSeparador(doc, "  ");
			agregarSegmento(doc, EstiloWindows.agruparBytesHex(res.nonceHexLE), EstiloWindows.SEG_NONCE_BG, EstiloWindows.SEG_NONCE_FG);
			pane80Bytes.setCaretPosition(0);
		} catch (Exception ignored) {
		}
	}

	private void agregarSegmento(StyledDocument doc, String texto, Color bg, Color fg) throws Exception {
		SimpleAttributeSet attr = new SimpleAttributeSet();
		StyleConstants.setBackground(attr, bg);
		StyleConstants.setForeground(attr, fg);
		StyleConstants.setFontFamily(attr, "Consolas");
		StyleConstants.setFontSize(attr, 12);
		StyleConstants.setBold(attr, true);
		doc.insertString(doc.getLength(), texto, attr);
	}

	private void agregarSeparador(StyledDocument doc, String texto) throws Exception {
		SimpleAttributeSet attr = new SimpleAttributeSet();
		StyleConstants.setBackground(attr, EstiloWindows.FONDO_SUTIL);
		StyleConstants.setForeground(attr, EstiloWindows.TEXTO_MUTED);
		doc.insertString(doc.getLength(), texto, attr);
	}

}
