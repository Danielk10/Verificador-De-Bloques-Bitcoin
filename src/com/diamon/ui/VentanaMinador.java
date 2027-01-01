package com.diamon.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

import com.diamon.bitcoin.BloqueBitcoin;
import com.diamon.bitcoin.ValidacionBloques;
import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin;
import com.diamon.utilidad.Binario;
import com.diamon.utilidad.FechaBitcoin;

/**
 * Interfaz Swing estilo Windows moderno (Look & Feel nativo del sistema).
 * Integra el verificador/minador de bloques Bitcoin con el conversor universal
 * de fechas y marcas de tiempo Unix (UTC y todas las zonas horarias IANA).
 */
public class VentanaMinador extends JFrame {

	private static final long serialVersionUID = 3L;

	// Paleta estilo Windows 11 limpio + acento Bitcoin
	private static final Color COLOR_FONDO = new Color(243, 243, 243);
	private static final Color COLOR_TARJETA = Color.WHITE;
	private static final Color COLOR_BORDE = new Color(220, 224, 230);
	private static final Color COLOR_HEADER = new Color(24, 34, 52);
	private static final Color COLOR_ACENTO_BTC = new Color(247, 147, 26);
	private static final Color COLOR_TEXTO = new Color(28, 32, 38);
	private static final Color COLOR_TEXTO_SUAVE = new Color(96, 106, 120);

	private static final Color ESTADO_NEUTRO_BG = new Color(240, 244, 248);
	private static final Color ESTADO_NEUTRO_FG = new Color(45, 55, 72);
	private static final Color ESTADO_NEUTRO_BR = new Color(203, 213, 225);

	private static final Color ESTADO_OK_BG = new Color(232, 245, 233);
	private static final Color ESTADO_OK_FG = new Color(27, 94, 32);
	private static final Color ESTADO_OK_BR = new Color(129, 199, 132);

	private static final Color ESTADO_ERR_BG = new Color(255, 235, 238);
	private static final Color ESTADO_ERR_FG = new Color(183, 28, 28);
	private static final Color ESTADO_ERR_BR = new Color(229, 115, 115);

	private static final Color ESTADO_INFO_BG = new Color(227, 242, 253);
	private static final Color ESTADO_INFO_FG = new Color(13, 71, 161);
	private static final Color ESTADO_INFO_BR = new Color(100, 181, 246);

	private static final Font FONT_TITULO = new Font("Segoe UI", Font.BOLD, 19);
	private static final Font FONT_SUBTITULO = new Font("Segoe UI", Font.PLAIN, 12);
	private static final Font FONT_SECCION = new Font("Segoe UI", Font.BOLD, 13);
	private static final Font FONT_LABEL = new Font("Segoe UI", Font.PLAIN, 12);
	private static final Font FONT_LABEL_BOLD = new Font("Segoe UI", Font.BOLD, 12);
	private static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 12);
	private static final Font FONT_ESTADO = new Font("Segoe UI", Font.BOLD, 13);

	private final CifradoSha256ProtocoloBitcoin cifrado256Bitcoin;
	private final FechaBitcoin fechaUtil;

	// Controles de cabecera
	private JComboBox<BloqueBitcoin> comboBloques;
	private JTextField versionField;
	private JTextField prevBlockField;
	private JTextField merkleRootField;
	private JTextField bitsField;
	private JTextField nonceField;

	// Controles de fecha / zona horaria universal
	private JRadioButton radioTimestamp;
	private JRadioButton radioFecha;
	private JTextField timestampHexField;
	private JTextField timestampDecField;
	private JComboBox<String> comboZona;
	private JTextField diaField;
	private JTextField mesField;
	private JTextField anoField;
	private JTextField horaField;
	private JTextField minutosField;
	private JTextField segundosField;
	private JLabel labelFechaUtc;
	private JLabel labelFechaZona;
	private JLabel labelFechaCaracas;

	// Controles de accion y salida
	private JButton btnVerificar;
	private JButton btnMinar;
	private JButton btnDetener;
	private JProgressBar barraProgreso;
	private JTextField targetField;
	private JTextField hashResultadoField;
	private JPanel panelEstado;
	private JLabel labelEstado;
	private JLabel labelVelocidad;
	private JLabel labelBloqueActual;

	// Control de hilos
	private final AtomicBoolean minando = new AtomicBoolean(false);
	private final AtomicBoolean cancelarMinado = new AtomicBoolean(false);
	private Thread hiloMinado;

	public VentanaMinador() {
		super("Verificador y Minador de Bloques Bitcoin");

		this.cifrado256Bitcoin = new CifradoSha256ProtocoloBitcoin();
		this.fechaUtil = new FechaBitcoin();

		construirUI();
		cargarBloque(ValidacionBloques.BLOQUES_REALES[2]); // Bloque #286819 (Righto)

		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setMinimumSize(new Dimension(900, 680));
		setSize(980, 740);
		setLocationRelativeTo(null);
		setVisible(true);
	}

	private void construirUI() {
		JPanel raiz = new JPanel(new BorderLayout());
		raiz.setBackground(COLOR_FONDO);
		setContentPane(raiz);

		// Encabezado superior moderno
		raiz.add(crearEncabezado(), BorderLayout.NORTH);

		// Contenido central en tarjetas con scroll suave si la pantalla es pequena
		JPanel cuerpo = new JPanel(new GridBagLayout());
		cuerpo.setBackground(COLOR_FONDO);
		cuerpo.setBorder(new EmptyBorder(12, 16, 12, 16));

		GridBagConstraints gc = new GridBagConstraints();
		gc.gridx = 0;
		gc.weightx = 1.0;
		gc.fill = GridBagConstraints.HORIZONTAL;
		gc.insets = new Insets(0, 0, 10, 0);

		gc.gridy = 0;
		cuerpo.add(crearTarjetaEjemplos(), gc);

		gc.gridy = 1;
		cuerpo.add(crearTarjetaCabecera(), gc);

		gc.gridy = 2;
		cuerpo.add(crearTarjetaFecha(), gc);

		gc.gridy = 3;
		cuerpo.add(crearTarjetaAcciones(), gc);

		gc.gridy = 4;
		gc.insets = new Insets(0, 0, 0, 0);
		cuerpo.add(crearTarjetaResultados(), gc);

		JScrollPane scroll = new JScrollPane(cuerpo);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		scroll.getViewport().setBackground(COLOR_FONDO);
		raiz.add(scroll, BorderLayout.CENTER);

		// Barra inferior de estado estilo Windows
		raiz.add(crearBarraInferior(), BorderLayout.SOUTH);
	}

	private JPanel crearEncabezado() {
		JPanel contenedor = new JPanel(new BorderLayout());
		contenedor.setBackground(COLOR_HEADER);

		JPanel acento = new JPanel();
		acento.setBackground(COLOR_ACENTO_BTC);
		acento.setPreferredSize(new Dimension(0, 4));
		contenedor.add(acento, BorderLayout.SOUTH);

		JPanel texto = new JPanel(new BorderLayout(12, 0));
		texto.setOpaque(false);
		texto.setBorder(new EmptyBorder(14, 20, 14, 20));

		// Insignia circular "B" estilizada
		JPanel insignia = new JPanel() {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				super.paintComponent(g);
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(COLOR_ACENTO_BTC);
				g2.fillOval(2, 2, 38, 38);
				g2.setColor(Color.WHITE);
				g2.setFont(new Font("Segoe UI", Font.BOLD, 22));
				g2.drawString("\u20BF", 14, 29);
				g2.dispose();
			}
		};
		insignia.setOpaque(false);
		insignia.setPreferredSize(new Dimension(42, 42));
		texto.add(insignia, BorderLayout.WEST);

		JPanel titulos = new JPanel(new GridBagLayout());
		titulos.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.anchor = GridBagConstraints.WEST;
		c.fill = GridBagConstraints.HORIZONTAL;

		JLabel titulo = new JLabel("Verificador y Minador de Bloques Bitcoin");
		titulo.setFont(FONT_TITULO);
		titulo.setForeground(Color.WHITE);
		c.gridy = 0;
		titulos.add(titulo, c);

		JLabel subtitulo = new JLabel(
				"Cabecera de 80 bytes \u00B7 Doble SHA-256 (little-endian) \u00B7 Fechas UTC y todas las zonas horarias IANA");
		subtitulo.setFont(FONT_SUBTITULO);
		subtitulo.setForeground(new Color(200, 212, 228));
		c.gridy = 1;
		titulos.add(subtitulo, c);

		texto.add(titulos, BorderLayout.CENTER);
		contenedor.add(texto, BorderLayout.CENTER);
		return contenedor;
	}

	private JPanel crearTarjeta(String tituloSeccion) {
		JPanel tarjeta = new JPanel(new BorderLayout(0, 8));
		tarjeta.setBackground(COLOR_TARJETA);
		tarjeta.setBorder(new CompoundBorder(new LineBorder(COLOR_BORDE, 1, true), new EmptyBorder(12, 16, 12, 16)));

		if (tituloSeccion != null && !tituloSeccion.isEmpty()) {
			JLabel lblTitulo = new JLabel(tituloSeccion);
			lblTitulo.setFont(FONT_SECCION);
			lblTitulo.setForeground(COLOR_HEADER);
			lblTitulo.setBorder(new CompoundBorder(
					BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(235, 238, 242)),
					new EmptyBorder(0, 0, 6, 0)));
			tarjeta.add(lblTitulo, BorderLayout.NORTH);
		}
		return tarjeta;
	}

	private JPanel crearTarjetaEjemplos() {
		JPanel tarjeta = crearTarjeta("Bloques reales de Bitcoin (verificaci\u00F3n r\u00E1pida)");
		JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
		fila.setOpaque(false);

		JLabel lbl = new JLabel("Seleccionar bloque:");
		lbl.setFont(FONT_LABEL_BOLD);
		lbl.setForeground(COLOR_TEXTO);

		comboBloques = new JComboBox<>(ValidacionBloques.BLOQUES_REALES);
		comboBloques.setFont(FONT_LABEL);
		comboBloques.setPreferredSize(new Dimension(280, 28));
		comboBloques.setSelectedIndex(2);

		JButton btnCargar = crearBoton("Cargar ejemplo", false);
		btnCargar.addActionListener(e -> {
			BloqueBitcoin b = (BloqueBitcoin) comboBloques.getSelectedItem();
			if (b != null) {
				cargarBloque(b);
			}
		});

		JButton btnCargarYVerificar = crearBoton("Cargar y verificar", true);
		btnCargarYVerificar.addActionListener(e -> {
			BloqueBitcoin b = (BloqueBitcoin) comboBloques.getSelectedItem();
			if (b != null) {
				cargarBloque(b);
				verificarBloque();
			}
		});

		fila.add(lbl);
		fila.add(comboBloques);
		fila.add(btnCargar);
		fila.add(btnCargarYVerificar);

		tarjeta.add(fila, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearTarjetaCabecera() {
		JPanel tarjeta = crearTarjeta("Cabecera del Bloque (80 bytes)");
		JPanel grid = new JPanel(new GridBagLayout());
		grid.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(4, 4, 4, 4);
		c.fill = GridBagConstraints.HORIZONTAL;

		versionField = crearCampoMono(12);
		bitsField = crearCampoMono(12);
		nonceField = crearCampoMono(12);
		prevBlockField = crearCampoMono(64);
		merkleRootField = crearCampoMono(64);

		// Fila compacta con Version, Bits y Nonce
		JPanel filaNumerica = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		filaNumerica.setOpaque(false);
		filaNumerica.add(etiquetaInline("Version (hex 4B):"));
		filaNumerica.add(versionField);
		filaNumerica.add(etiquetaInline("Bits / Target (hex 4B):"));
		filaNumerica.add(bitsField);
		filaNumerica.add(etiquetaInline("Nonce inicial (hex 4B):"));
		filaNumerica.add(nonceField);

		c.gridx = 0;
		c.gridy = 0;
		c.gridwidth = 2;
		c.weightx = 1.0;
		grid.add(filaNumerica, c);

		c.gridwidth = 1;
		agregarFilaGrid(grid, c, 1, "Hash bloque anterior (32B):", prevBlockField);
		agregarFilaGrid(grid, c, 2, "Merkle Root (32B):", merkleRootField);

		tarjeta.add(grid, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearTarjetaFecha() {
		JPanel tarjeta = crearTarjeta("Marca de Tiempo / Fecha Bitcoin (Universal: UTC y cualquier pa\u00EDs)");
		JPanel grid = new JPanel(new GridBagLayout());
		grid.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(4, 4, 4, 4);
		c.fill = GridBagConstraints.HORIZONTAL;

		radioTimestamp = new JRadioButton("Timestamp directo", true);
		radioFecha = new JRadioButton("Fecha y hora local/UTC", false);
		radioTimestamp.setOpaque(false);
		radioFecha.setOpaque(false);
		radioTimestamp.setFont(FONT_LABEL_BOLD);
		radioFecha.setFont(FONT_LABEL_BOLD);
		radioTimestamp.setForeground(COLOR_TEXTO);
		radioFecha.setForeground(COLOR_TEXTO);

		ButtonGroup grupo = new ButtonGroup();
		grupo.add(radioTimestamp);
		grupo.add(radioFecha);

		timestampHexField = crearCampoMono(10);
		timestampDecField = crearCampoMono(12);
		JButton btnTsAFecha = crearBoton("Timestamp \u2192 Fecha", false);
		JButton btnAhora = crearBoton("Ahora (UTC)", false);

		comboZona = new JComboBox<>(construirListaZonas());
		comboZona.setFont(FONT_LABEL);
		comboZona.setMaximumRowCount(14);
		comboZona.setPreferredSize(new Dimension(210, 26));
		comboZona.setSelectedItem("America/Caracas");

		diaField = crearCampoMono(3);
		mesField = crearCampoMono(3);
		anoField = crearCampoMono(5);
		horaField = crearCampoMono(3);
		minutosField = crearCampoMono(3);
		segundosField = crearCampoMono(3);
		diaField.setText("20");
		mesField.setText("2");
		anoField.setText("2014");
		horaField.setText("4");
		minutosField.setText("57");
		segundosField.setText("25");
		JButton btnFechaATs = crearBoton("Fecha \u2192 Timestamp", false);

		radioTimestamp.addActionListener(e -> actualizarModoFecha());
		radioFecha.addActionListener(e -> actualizarModoFecha());
		btnTsAFecha.addActionListener(e -> convertirTimestampAFecha());
		btnFechaATs.addActionListener(e -> convertirFechaATimestamp());
		btnAhora.addActionListener(e -> usarHoraActualUtc());
		comboZona.addActionListener(e -> refrescarEtiquetaZonaActual());

		// Fila 0: Timestamp
		c.gridy = 0;
		c.gridx = 0;
		c.weightx = 0.0;
		grid.add(radioTimestamp, c);

		JPanel panelTs = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
		panelTs.setOpaque(false);
		panelTs.add(etiquetaInline("Hex (4B):"));
		panelTs.add(timestampHexField);
		panelTs.add(etiquetaInline("Unix (s):"));
		panelTs.add(timestampDecField);
		panelTs.add(btnTsAFecha);
		panelTs.add(btnAhora);
		c.gridx = 1;
		c.weightx = 1.0;
		grid.add(panelTs, c);

		// Fila 1: Fecha
		c.gridy = 1;
		c.gridx = 0;
		c.weightx = 0.0;
		grid.add(radioFecha, c);

		JPanel panelFecha = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		panelFecha.setOpaque(false);
		panelFecha.add(etiquetaInline("D:"));
		panelFecha.add(diaField);
		panelFecha.add(etiquetaInline("M:"));
		panelFecha.add(mesField);
		panelFecha.add(etiquetaInline("A:"));
		panelFecha.add(anoField);
		panelFecha.add(etiquetaInline("H:"));
		panelFecha.add(horaField);
		panelFecha.add(etiquetaInline("m:"));
		panelFecha.add(minutosField);
		panelFecha.add(etiquetaInline("s:"));
		panelFecha.add(segundosField);
		panelFecha.add(etiquetaInline("Zona:"));
		panelFecha.add(comboZona);
		panelFecha.add(btnFechaATs);
		c.gridx = 1;
		c.weightx = 1.0;
		grid.add(panelFecha, c);

		// Fila 2: Etiquetas informativas en panel suave
		JPanel panelInfo = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 4));
		panelInfo.setBackground(new Color(248, 250, 252));
		panelInfo.setBorder(new CompoundBorder(
				new LineBorder(new Color(226, 232, 240), 1, true),
				new EmptyBorder(4, 10, 4, 10)));

		labelFechaUtc = new JLabel("UTC: -");
		labelFechaZona = new JLabel("Zona seleccionada: -");
		labelFechaCaracas = new JLabel("Caracas: -");
		labelFechaUtc.setFont(FONT_LABEL_BOLD);
		labelFechaUtc.setForeground(COLOR_HEADER);
		labelFechaZona.setFont(FONT_LABEL);
		labelFechaZona.setForeground(COLOR_TEXTO);
		labelFechaCaracas.setFont(FONT_LABEL);
		labelFechaCaracas.setForeground(COLOR_TEXTO_SUAVE);

		panelInfo.add(labelFechaUtc);
		panelInfo.add(labelFechaZona);
		panelInfo.add(labelFechaCaracas);

		c.gridy = 2;
		c.gridx = 0;
		c.gridwidth = 2;
		c.insets = new Insets(6, 4, 2, 4);
		grid.add(panelInfo, c);

		actualizarModoFecha();
		tarjeta.add(grid, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearTarjetaAcciones() {
		JPanel panel = new JPanel(new BorderLayout(12, 0));
		panel.setOpaque(false);

		JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		botones.setOpaque(false);

		btnVerificar = crearBoton("Verificar Bloque (Doble SHA-256)", true);
		btnMinar = crearBoton("Minar desde Nonce", false);
		btnDetener = crearBoton("Detener", false);
		btnDetener.setEnabled(false);

		btnVerificar.setPreferredSize(new Dimension(240, 34));
		btnMinar.setPreferredSize(new Dimension(160, 34));
		btnDetener.setPreferredSize(new Dimension(100, 34));

		btnVerificar.addActionListener(e -> verificarBloque());
		btnMinar.addActionListener(e -> iniciarMinado());
		btnDetener.addActionListener(e -> detenerMinado());

		botones.add(btnVerificar);
		botones.add(btnMinar);
		botones.add(btnDetener);

		barraProgreso = new JProgressBar();
		barraProgreso.setPreferredSize(new Dimension(200, 14));
		barraProgreso.setVisible(false);

		JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
		derecha.setOpaque(false);
		labelVelocidad = new JLabel("Velocidad: -");
		labelVelocidad.setFont(FONT_LABEL);
		labelVelocidad.setForeground(COLOR_TEXTO_SUAVE);
		derecha.add(barraProgreso);
		derecha.add(labelVelocidad);

		panel.add(botones, BorderLayout.WEST);
		panel.add(derecha, BorderLayout.EAST);
		return panel;
	}

	private JPanel crearTarjetaResultados() {
		JPanel tarjeta = crearTarjeta("Resultado de Verificaci\u00F3n");
		JPanel grid = new JPanel(new GridBagLayout());
		grid.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(4, 4, 4, 4);
		c.fill = GridBagConstraints.HORIZONTAL;

		targetField = crearCampoMono(64);
		targetField.setEditable(false);
		targetField.setBackground(new Color(248, 250, 252));

		hashResultadoField = crearCampoMono(64);
		hashResultadoField.setEditable(false);
		hashResultadoField.setBackground(new Color(248, 250, 252));

		JButton btnCopiarTarget = crearBotonCopiar(targetField);
		JButton btnCopiarHash = crearBotonCopiar(hashResultadoField);

		agregarFilaConBoton(grid, c, 0, "Target (dificultad):", targetField, btnCopiarTarget);
		agregarFilaConBoton(grid, c, 1, "Hash calculado:", hashResultadoField, btnCopiarHash);

		// Banner de estado coloreado
		panelEstado = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
		labelEstado = new JLabel("Estado: Listo.");
		labelEstado.setFont(FONT_ESTADO);
		panelEstado.add(labelEstado);
		establecerEstado("Listo. Selecciona un bloque de ejemplo o introduce una cabecera.", ESTADO_NEUTRO_BG,
				ESTADO_NEUTRO_FG, ESTADO_NEUTRO_BR);

		c.gridx = 0;
		c.gridy = 2;
		c.gridwidth = 3;
		c.weightx = 1.0;
		c.insets = new Insets(8, 4, 2, 4);
		grid.add(panelEstado, c);

		tarjeta.add(grid, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearBarraInferior() {
		JPanel barra = new JPanel(new BorderLayout());
		barra.setBackground(new Color(233, 236, 240));
		barra.setBorder(new CompoundBorder(
				BorderFactory.createMatteBorder(1, 0, 0, 0, COLOR_BORDE),
				new EmptyBorder(4, 16, 4, 16)));

		labelBloqueActual = new JLabel("Sin bloque cargado");
		labelBloqueActual.setFont(new Font("Segoe UI", Font.PLAIN, 11));
		labelBloqueActual.setForeground(COLOR_TEXTO_SUAVE);

		JLabel zonaSistema = new JLabel("Zona del sistema: " + ZoneId.systemDefault().getId() + "  |  Java "
				+ System.getProperty("java.version"));
		zonaSistema.setFont(new Font("Segoe UI", Font.PLAIN, 11));
		zonaSistema.setForeground(COLOR_TEXTO_SUAVE);

		barra.add(labelBloqueActual, BorderLayout.WEST);
		barra.add(zonaSistema, BorderLayout.EAST);
		return barra;
	}

	private String[] construirListaZonas() {
		List<String> zonas = new ArrayList<>();
		zonas.add("UTC");
		zonas.add("America/Caracas");
		String sistema = ZoneId.systemDefault().getId();
		if (!zonas.contains(sistema)) {
			zonas.add(sistema);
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

	private JTextField crearCampoMono(int columnas) {
		JTextField campo = new JTextField(columnas);
		campo.setFont(FONT_MONO);
		campo.setMargin(new Insets(3, 6, 3, 6));
		return campo;
	}

	private JLabel etiquetaInline(String texto) {
		JLabel lbl = new JLabel(texto);
		lbl.setFont(FONT_LABEL);
		lbl.setForeground(COLOR_TEXTO);
		return lbl;
	}

	private JButton crearBoton(String texto, boolean primario) {
		JButton btn = new JButton(texto);
		btn.setFont(primario ? FONT_LABEL_BOLD : FONT_LABEL);
		btn.setFocusPainted(false);
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return btn;
	}

	private JButton crearBotonCopiar(JTextField origen) {
		JButton btn = crearBoton("Copiar", false);
		btn.setPreferredSize(new Dimension(74, 26));
		btn.addActionListener(e -> {
			String txt = origen.getText();
			if (txt != null && !txt.isEmpty()) {
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(txt), null);
				labelBloqueActual.setText("Copiado al portapapeles.");
			}
		});
		return btn;
	}

	private void agregarFilaGrid(JPanel panel, GridBagConstraints c, int fila, String etiqueta, JComponent comp) {
		c.gridx = 0;
		c.gridy = fila;
		c.weightx = 0.0;
		JLabel lbl = new JLabel(etiqueta);
		lbl.setFont(FONT_LABEL);
		lbl.setForeground(COLOR_TEXTO);
		panel.add(lbl, c);

		c.gridx = 1;
		c.weightx = 1.0;
		panel.add(comp, c);
	}

	private void agregarFilaConBoton(JPanel panel, GridBagConstraints c, int fila, String etiqueta, JComponent comp,
			JButton boton) {
		c.gridwidth = 1;
		c.gridx = 0;
		c.gridy = fila;
		c.weightx = 0.0;
		JLabel lbl = new JLabel(etiqueta);
		lbl.setFont(FONT_LABEL);
		lbl.setForeground(COLOR_TEXTO);
		panel.add(lbl, c);

		c.gridx = 1;
		c.weightx = 1.0;
		panel.add(comp, c);

		c.gridx = 2;
		c.weightx = 0.0;
		panel.add(boton, c);
	}

	private void establecerEstado(String texto, Color bg, Color fg, Color borde) {
		Border b = new CompoundBorder(new LineBorder(borde, 1, true), new EmptyBorder(4, 10, 4, 10));
		panelEstado.setBackground(bg);
		panelEstado.setBorder(b);
		labelEstado.setForeground(fg);
		labelEstado.setText(texto);
	}

	private void actualizarModoFecha() {
		boolean porFecha = radioFecha.isSelected();
		diaField.setEnabled(porFecha);
		mesField.setEnabled(porFecha);
		anoField.setEnabled(porFecha);
		horaField.setEnabled(porFecha);
		minutosField.setEnabled(porFecha);
		segundosField.setEnabled(porFecha);
		comboZona.setEnabled(porFecha);

		timestampHexField.setEnabled(!porFecha);
		timestampDecField.setEnabled(!porFecha);
	}

	private void cargarBloque(BloqueBitcoin b) {
		detenerMinado();
		versionField.setText(b.getVersionHex());
		prevBlockField.setText(b.hashBloqueAnterior);
		merkleRootField.setText(b.merkleRoot);
		bitsField.setText(b.getBitsHex());
		nonceField.setText(b.getNonceHex());

		timestampHexField.setText(b.getMarcaDeTiempoHex());
		timestampDecField.setText(Long.toString(b.marcaDeTiempo));
		actualizarEtiquetasFecha(b.marcaDeTiempo);

		targetField.setText("");
		hashResultadoField.setText("");
		labelVelocidad.setText("Velocidad: -");
		labelBloqueActual.setText("Bloque cargado: " + b.nombre);
		establecerEstado("Cargado " + b.nombre + ". Pulsa \"Verificar Bloque\" para validar.",
				ESTADO_NEUTRO_BG, ESTADO_NEUTRO_FG, ESTADO_NEUTRO_BR);
	}

	private void usarHoraActualUtc() {
		long ahora = fechaUtil.timestampAhora();
		timestampHexField.setText(Binario.uint32AHex(ahora));
		timestampDecField.setText(Long.toString(ahora));
		actualizarEtiquetasFecha(ahora);
		labelBloqueActual.setText("Timestamp actualizado a la hora UTC actual.");
	}

	private long obtenerTimestampActual() {
		if (radioFecha.isSelected()) {
			int d = Integer.parseInt(diaField.getText().trim());
			int m = Integer.parseInt(mesField.getText().trim());
			int a = Integer.parseInt(anoField.getText().trim());
			int h = Integer.parseInt(horaField.getText().trim());
			int min = Integer.parseInt(minutosField.getText().trim());
			int s = Integer.parseInt(segundosField.getText().trim());
			ZoneId zona = ZoneId.of((String) comboZona.getSelectedItem());
			long ts = fechaUtil.fechaLocalATimestamp(d, m, a, h, min, s, zona);
			timestampHexField.setText(Binario.uint32AHex(ts));
			timestampDecField.setText(Long.toString(ts));
			actualizarEtiquetasFecha(ts);
			return ts;
		}
		String hex = timestampHexField.getText().trim();
		long ts;
		if (!hex.isEmpty()) {
			ts = cifrado256Bitcoin.getBinario().hexadecimalDecimalOchoDigitos4Bytes(hex);
			timestampDecField.setText(Long.toString(ts));
		} else {
			ts = Long.parseUnsignedLong(timestampDecField.getText().trim());
			timestampHexField.setText(Binario.uint32AHex(ts));
		}
		actualizarEtiquetasFecha(ts);
		return ts;
	}

	private void convertirTimestampAFecha() {
		try {
			long ts;
			String dec = timestampDecField.getText().trim();
			if (!dec.isEmpty()) {
				ts = Long.parseUnsignedLong(dec);
				timestampHexField.setText(Binario.uint32AHex(ts));
			} else {
				ts = cifrado256Bitcoin.getBinario().hexadecimalDecimalOchoDigitos4Bytes(timestampHexField.getText());
				timestampDecField.setText(Long.toString(ts));
			}
			actualizarEtiquetasFecha(ts);
		} catch (Exception ex) {
			mostrarError("Timestamp inv\u00E1lido: " + ex.getMessage());
		}
	}

	private void convertirFechaATimestamp() {
		try {
			int d = Integer.parseInt(diaField.getText().trim());
			int m = Integer.parseInt(mesField.getText().trim());
			int a = Integer.parseInt(anoField.getText().trim());
			int h = Integer.parseInt(horaField.getText().trim());
			int min = Integer.parseInt(minutosField.getText().trim());
			int s = Integer.parseInt(segundosField.getText().trim());
			ZoneId zona = ZoneId.of((String) comboZona.getSelectedItem());
			long ts = fechaUtil.fechaLocalATimestamp(d, m, a, h, min, s, zona);
			timestampHexField.setText(Binario.uint32AHex(ts));
			timestampDecField.setText(Long.toString(ts));
			actualizarEtiquetasFecha(ts);
		} catch (Exception ex) {
			mostrarError("Fecha inv\u00E1lida: " + ex.getMessage());
		}
	}

	private void refrescarEtiquetaZonaActual() {
		String dec = timestampDecField.getText().trim();
		if (!dec.isEmpty()) {
			try {
				actualizarEtiquetasFecha(Long.parseUnsignedLong(dec));
			} catch (NumberFormatException ignored) {
			}
		}
	}

	private void actualizarEtiquetasFecha(long ts) {
		labelFechaUtc.setText("UTC: " + fechaUtil.formatearUtc(ts));
		String zonaSel = (String) comboZona.getSelectedItem();
		if (zonaSel != null && !"UTC".equals(zonaSel) && !"America/Caracas".equals(zonaSel)) {
			labelFechaZona.setVisible(true);
			labelFechaZona.setText(zonaSel + ": " + fechaUtil.formatearZona(ts, ZoneId.of(zonaSel)));
		} else {
			labelFechaZona.setVisible(false);
		}
		labelFechaCaracas.setText("Caracas: " + fechaUtil.formatearZona(ts, FechaBitcoin.ZONA_CARACAS));
	}

	private void verificarBloque() {
		detenerMinado();
		try {
			long ts = obtenerTimestampActual();
			String versionHex = versionField.getText();
			String prevHex = prevBlockField.getText();
			String merkleHex = merkleRootField.getText();
			String bitsHex = bitsField.getText();
			String nonceHex = nonceField.getText();

			String hash = cifrado256Bitcoin.generarHashDeBloqueBitcoin(
					versionHex, prevHex, merkleHex, Binario.uint32AHex(ts), bitsHex, nonceHex);
			String target = cifrado256Bitcoin.getBinario().obtenerObjetivoDeDificultad(bitsHex);
			boolean valido = cifrado256Bitcoin.cumpleDificultad(hash, bitsHex);

			targetField.setText(target);
			hashResultadoField.setText(hash);
			if (valido) {
				establecerEstado("\u2714  BLOQUE V\u00C1LIDO: el hash es menor que el target de dificultad.",
						ESTADO_OK_BG, ESTADO_OK_FG, ESTADO_OK_BR);
			} else {
				establecerEstado("\u2716  Hash calculado NO cumple la dificultad (hash >= target).",
						ESTADO_ERR_BG, ESTADO_ERR_FG, ESTADO_ERR_BR);
			}
		} catch (Exception ex) {
			mostrarError("Error al verificar: " + ex.getMessage());
		}
	}

	private void iniciarMinado() {
		if (minando.get()) {
			return;
		}
		final long version;
		final String prevHex;
		final String merkleHex;
		final long ts;
		final long bits;
		final long nonceInicio;
		final String targetHex;

		try {
			Binario b = cifrado256Bitcoin.getBinario();
			version = b.hexadecimalDecimalOchoDigitos4Bytes(versionField.getText());
			prevHex = prevBlockField.getText();
			merkleHex = merkleRootField.getText();
			ts = obtenerTimestampActual();
			bits = b.hexadecimalDecimalOchoDigitos4Bytes(bitsField.getText());
			nonceInicio = b.hexadecimalDecimalOchoDigitos4Bytes(nonceField.getText());
			targetHex = b.obtenerObjetivoDeDificultad(bitsField.getText());
			cifrado256Bitcoin.construirCabecera(version, prevHex, merkleHex, ts, bits, nonceInicio);
		} catch (Exception ex) {
			mostrarError("Datos inv\u00E1lidos para minar: " + ex.getMessage());
			return;
		}

		targetField.setText(targetHex);
		cancelarMinado.set(false);
		minando.set(true);
		btnMinar.setEnabled(false);
		btnVerificar.setEnabled(false);
		btnDetener.setEnabled(true);
		barraProgreso.setIndeterminate(true);
		barraProgreso.setVisible(true);
		establecerEstado("Minando desde nonce 0x" + Binario.uint32AHex(nonceInicio) + "...",
				ESTADO_INFO_BG, ESTADO_INFO_FG, ESTADO_INFO_BR);

		hiloMinado = new Thread(() -> ejecutarMinado(version, prevHex, merkleHex, ts, bits, nonceInicio),
				"Hilo-Minador-Bitcoin");
		hiloMinado.setDaemon(true);
		hiloMinado.start();
	}

	private void ejecutarMinado(long version, String prevHex, String merkleHex, long ts, long bits, long nonceInicio) {
		try {
			byte[] cabecera = cifrado256Bitcoin.construirCabecera(version, prevHex, merkleHex, ts, bits, nonceInicio);
			ByteBuffer buffer = ByteBuffer.wrap(cabecera).order(ByteOrder.LITTLE_ENDIAN);
			byte[] targetBE = Binario.compactBitsATargetBytes(bits);
			MessageDigest sha256 = CifradoSha256ProtocoloBitcoin.crearSha256();

			long ultimoReporte = System.nanoTime();
			long intentosDesdeReporte = 0;

			for (long nonce = nonceInicio; nonce <= CifradoSha256ProtocoloBitcoin.MAX_NONCE; nonce++) {
				if (cancelarMinado.get()) {
					final long nDetenido = nonce;
					SwingUtilities.invokeLater(() -> establecerEstado(
							"Minado detenido en nonce " + nDetenido + " (0x" + Binario.uint32AHex(nDetenido) + ").",
							ESTADO_NEUTRO_BG, ESTADO_NEUTRO_FG, ESTADO_NEUTRO_BR));
					return;
				}

				buffer.putInt(76, (int) (nonce & 0xFFFFFFFFL));
				byte[] hashLE = cifrado256Bitcoin.dobleSha256(cabecera, sha256);
				intentosDesdeReporte++;

				if (Binario.esHashMenorQueTarget(hashLE, targetBE)) {
					final long nonceEncontrado = nonce;
					final String hashHex = Binario.bytesToHex(Binario.invertirBytes(hashLE));
					SwingUtilities.invokeLater(() -> {
						nonceField.setText(Binario.uint32AHex(nonceEncontrado));
						hashResultadoField.setText(hashHex);
						establecerEstado(
								"\u2714  \u00A1BLOQUE EXTRA\u00CDDO! Nonce = " + nonceEncontrado
										+ " (0x" + Binario.uint32AHex(nonceEncontrado) + ")",
								ESTADO_OK_BG, ESTADO_OK_FG, ESTADO_OK_BR);
					});
					return;
				}

				long ahora = System.nanoTime();
				if (ahora - ultimoReporte >= 200_000_000L) {
					double segundos = (ahora - ultimoReporte) / 1_000_000_000.0;
					double dobleHashPorSeg = intentosDesdeReporte / segundos;
					final long nonceActual = nonce;
					SwingUtilities.invokeLater(() -> {
						nonceField.setText(Binario.uint32AHex(nonceActual));
						labelVelocidad.setText(String.format("Velocidad: %,.0f Hash/s | %,.0f Doble Hash/s",
								dobleHashPorSeg * 2.0, dobleHashPorSeg));
					});
					ultimoReporte = ahora;
					intentosDesdeReporte = 0;
				}
			}

			SwingUtilities.invokeLater(() -> establecerEstado(
					"Se agot\u00F3 el rango completo de nonce (0..0xFFFFFFFF) sin encontrar soluci\u00F3n.",
					ESTADO_ERR_BG, ESTADO_ERR_FG, ESTADO_ERR_BR));
		} finally {
			minando.set(false);
			SwingUtilities.invokeLater(() -> {
				btnMinar.setEnabled(true);
				btnVerificar.setEnabled(true);
				btnDetener.setEnabled(false);
				barraProgreso.setVisible(false);
			});
		}
	}

	private void detenerMinado() {
		cancelarMinado.set(true);
		Thread t = hiloMinado;
		if (t != null && t.isAlive()) {
			try {
				t.join(1000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	private void mostrarError(String mensaje) {
		JOptionPane.showMessageDialog(this, mensaje, "Error", JOptionPane.ERROR_MESSAGE);
		establecerEstado(mensaje, ESTADO_ERR_BG, ESTADO_ERR_FG, ESTADO_ERR_BR);
	}

}
