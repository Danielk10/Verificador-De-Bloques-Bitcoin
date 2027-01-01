package com.diamon.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import com.diamon.bitcoin.BloqueBitcoin;
import com.diamon.bitcoin.ValidacionBloques;
import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin;
import com.diamon.utilidad.Binario;
import com.diamon.utilidad.FechaBitcoin;

/**
 * Interfaz Swing unificada: integra el verificador/minador de bloques Bitcoin
 * con la herramienta de fechas y zonas horarias (UTC / Local).
 */
public class VentanaMinador extends JFrame {

	private static final long serialVersionUID = 2L;

	private final CifradoSha256ProtocoloBitcoin cifrado256Bitcoin;
	private final FechaBitcoin fechaUtil;

	private JComboBox<BloqueBitcoin> comboBloques;
	private JTextField versionField;
	private JTextField prevBlockField;
	private JTextField merkleRootField;
	private JTextField bitsField;
	private JTextField nonceField;

	// Seccion de fecha / timestamp integrada (antes proyecto Fecha-Bitcoin)
	private JRadioButton radioTimestampHex;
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
	private JLabel labelFechaCaracas;

	// Acciones y salida
	private JButton btnVerificar;
	private JButton btnMinar;
	private JButton btnDetener;
	private JTextField hashResultadoField;
	private JTextField targetField;
	private JLabel labelEstado;
	private JLabel labelVelocidad;

	// Control del hilo de minado
	private final AtomicBoolean minando = new AtomicBoolean(false);
	private final AtomicBoolean cancelarMinado = new AtomicBoolean(false);
	private Thread hiloMinado;

	public VentanaMinador() {
		super("Verificador y Minador de Bloques Bitcoin (Fecha UTC integrada)");

		this.cifrado256Bitcoin = new CifradoSha256ProtocoloBitcoin();
		this.fechaUtil = new FechaBitcoin();

		construirUI();
		cargarBloque(ValidacionBloques.BLOQUES_REALES[2]); // Bloque #286819 (Righto)

		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		pack();
		setMinimumSize(getSize());
		setLocationRelativeTo(null);
		setVisible(true);
	}

	private void construirUI() {
		setLayout(new BorderLayout(8, 8));

		JPanel panelPrincipal = new JPanel(new GridBagLayout());
		panelPrincipal.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(4, 4, 4, 4);
		c.fill = GridBagConstraints.HORIZONTAL;
		int fila = 0;

		// Selector de bloques reales de ejemplo
		comboBloques = new JComboBox<>(ValidacionBloques.BLOQUES_REALES);
		comboBloques.setSelectedIndex(2);
		JButton btnCargarEjemplo = new JButton("Cargar ejemplo");
		btnCargarEjemplo.addActionListener(e -> {
			BloqueBitcoin seleccionado = (BloqueBitcoin) comboBloques.getSelectedItem();
			if (seleccionado != null) {
				cargarBloque(seleccionado);
			}
		});
		JPanel panelEjemplo = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		panelEjemplo.add(comboBloques);
		panelEjemplo.add(btnCargarEjemplo);
		agregarFila(panelPrincipal, c, fila++, "Bloque de ejemplo:", panelEjemplo);

		versionField = new JTextField(12);
		prevBlockField = new JTextField(66);
		merkleRootField = new JTextField(66);
		bitsField = new JTextField(12);
		nonceField = new JTextField(12);

		agregarFila(panelPrincipal, c, fila++, "Version (hex 4B):", versionField);
		agregarFila(panelPrincipal, c, fila++, "Hash bloque anterior (hex 32B):", prevBlockField);
		agregarFila(panelPrincipal, c, fila++, "Merkle Root (hex 32B):", merkleRootField);

		// Panel de Fecha y Timestamp integrado
		JPanel panelFecha = construirPanelFecha();
		c.gridx = 0;
		c.gridy = fila++;
		c.gridwidth = 2;
		c.weightx = 1.0;
		panelPrincipal.add(panelFecha, c);
		c.gridwidth = 1;

		agregarFila(panelPrincipal, c, fila++, "Bits / Target compacto (hex 4B):", bitsField);
		agregarFila(panelPrincipal, c, fila++, "Nonce inicial (hex 4B):", nonceField);

		// Botones de accion
		btnVerificar = new JButton("Verificar Bloque (Doble SHA-256)");
		btnMinar = new JButton("Minar desde Nonce");
		btnDetener = new JButton("Detener");
		btnDetener.setEnabled(false);

		btnVerificar.addActionListener(e -> verificarBloque());
		btnMinar.addActionListener(e -> iniciarMinado());
		btnDetener.addActionListener(e -> detenerMinado());

		JPanel panelBotones = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
		panelBotones.add(btnVerificar);
		panelBotones.add(btnMinar);
		panelBotones.add(btnDetener);

		c.gridx = 0;
		c.gridy = fila++;
		c.gridwidth = 2;
		panelPrincipal.add(panelBotones, c);
		c.gridwidth = 1;

		// Resultados
		hashResultadoField = new JTextField(66);
		hashResultadoField.setEditable(false);
		targetField = new JTextField(66);
		targetField.setEditable(false);
		labelEstado = new JLabel("Estado: Listo.");
		labelVelocidad = new JLabel("Velocidad: -");

		agregarFila(panelPrincipal, c, fila++, "Target (dificultad):", targetField);
		agregarFila(panelPrincipal, c, fila++, "Hash calculado:", hashResultadoField);

		c.gridx = 0;
		c.gridy = fila++;
		c.gridwidth = 2;
		panelPrincipal.add(labelEstado, c);

		c.gridx = 0;
		c.gridy = fila;
		c.gridwidth = 2;
		panelPrincipal.add(labelVelocidad, c);

		add(panelPrincipal, BorderLayout.CENTER);
	}

	private JPanel construirPanelFecha() {
		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBorder(BorderFactory.createTitledBorder("Marca de Tiempo / Fecha Bitcoin (UTC y Zona Horaria)"));
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(3, 4, 3, 4);
		c.fill = GridBagConstraints.HORIZONTAL;

		radioTimestampHex = new JRadioButton("Timestamp directo", true);
		radioFecha = new JRadioButton("Fecha y hora", false);
		ButtonGroup grupo = new ButtonGroup();
		grupo.add(radioTimestampHex);
		grupo.add(radioFecha);

		timestampHexField = new JTextField(10);
		timestampDecField = new JTextField(12);
		JButton btnTsAFecha = new JButton("Timestamp -> Fecha");

		comboZona = new JComboBox<>(new String[] { "UTC", "America/Caracas", ZoneId.systemDefault().getId() });
		diaField = new JTextField("20", 3);
		mesField = new JTextField("2", 3);
		anoField = new JTextField("2014", 5);
		horaField = new JTextField("4", 3);
		minutosField = new JTextField("57", 3);
		segundosField = new JTextField("25", 3);
		JButton btnFechaATs = new JButton("Fecha -> Timestamp");

		labelFechaUtc = new JLabel("UTC: -");
		labelFechaCaracas = new JLabel("America/Caracas: -");

		radioTimestampHex.addActionListener(e -> actualizarModoFecha());
		radioFecha.addActionListener(e -> actualizarModoFecha());
		btnTsAFecha.addActionListener(e -> convertirTimestampAFecha());
		btnFechaATs.addActionListener(e -> convertirFechaATimestamp());

		// Fila 0: Timestamp
		c.gridy = 0;
		c.gridx = 0;
		panel.add(radioTimestampHex, c);
		JPanel panelTs = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		panelTs.add(new JLabel("Hex (4B):"));
		panelTs.add(timestampHexField);
		panelTs.add(new JLabel("Unix (s):"));
		panelTs.add(timestampDecField);
		panelTs.add(btnTsAFecha);
		c.gridx = 1;
		c.weightx = 1.0;
		panel.add(panelTs, c);

		// Fila 1: Fecha
		c.gridy = 1;
		c.gridx = 0;
		c.weightx = 0;
		panel.add(radioFecha, c);
		JPanel panelCamposFecha = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		panelCamposFecha.add(new JLabel("D:"));
		panelCamposFecha.add(diaField);
		panelCamposFecha.add(new JLabel("M:"));
		panelCamposFecha.add(mesField);
		panelCamposFecha.add(new JLabel("A:"));
		panelCamposFecha.add(anoField);
		panelCamposFecha.add(new JLabel("H:"));
		panelCamposFecha.add(horaField);
		panelCamposFecha.add(new JLabel("m:"));
		panelCamposFecha.add(minutosField);
		panelCamposFecha.add(new JLabel("s:"));
		panelCamposFecha.add(segundosField);
		panelCamposFecha.add(new JLabel("Zona:"));
		panelCamposFecha.add(comboZona);
		panelCamposFecha.add(btnFechaATs);
		c.gridx = 1;
		c.weightx = 1.0;
		panel.add(panelCamposFecha, c);

		// Fila 2: Conversión informativa
		c.gridy = 2;
		c.gridx = 0;
		c.gridwidth = 2;
		JPanel panelInfo = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
		panelInfo.add(labelFechaUtc);
		panelInfo.add(labelFechaCaracas);
		panel.add(panelInfo, c);

		actualizarModoFecha();
		return panel;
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

	private void agregarFila(JPanel panel, GridBagConstraints c, int fila, String etiqueta, java.awt.Component comp) {
		c.gridx = 0;
		c.gridy = fila;
		c.weightx = 0.0;
		panel.add(new JLabel(etiqueta), c);

		c.gridx = 1;
		c.weightx = 1.0;
		panel.add(comp, c);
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
		labelEstado.setText("Estado: Cargado " + b.nombre);
		labelVelocidad.setText("Velocidad: -");
		hashResultadoField.setText("");
		targetField.setText("");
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
			mostrarError("Timestamp invalido: " + ex.getMessage());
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
			mostrarError("Fecha invalida: " + ex.getMessage());
		}
	}

	private void actualizarEtiquetasFecha(long ts) {
		labelFechaUtc.setText("UTC: " + fechaUtil.formatearUtc(ts));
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
			labelEstado.setText(valido
					? "Estado: BLOQUE VALIDO (hash < target)."
					: "Estado: Hash calculado NO cumple la dificultad (hash >= target).");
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
			mostrarError("Datos invalidos para minar: " + ex.getMessage());
			return;
		}

		targetField.setText(targetHex);
		cancelarMinado.set(false);
		minando.set(true);
		btnMinar.setEnabled(false);
		btnVerificar.setEnabled(false);
		btnDetener.setEnabled(true);
		labelEstado.setText("Estado: Minando desde nonce 0x" + Binario.uint32AHex(nonceInicio) + "...");

		hiloMinado = new Thread(() -> ejecutarMinado(version, prevHex, merkleHex, ts, bits, nonceInicio),
				"Hilo-Minador-Bitcoin");
		hiloMinado.setDaemon(true);
		hiloMinado.start();
	}

	private void ejecutarMinado(long version, String prevHex, String merkleHex, long ts, long bits, long nonceInicio) {
		try {
			byte[] cabecera = cifrado256Bitcoin.construirCabecera(version, prevHex, merkleHex, ts, bits, nonceInicio);
			java.nio.ByteBuffer buffer = java.nio.ByteBuffer.wrap(cabecera).order(java.nio.ByteOrder.LITTLE_ENDIAN);
			byte[] targetBE = Binario.compactBitsATargetBytes(bits);
			java.security.MessageDigest sha256 = CifradoSha256ProtocoloBitcoin.crearSha256();

			long ultimoReporte = System.nanoTime();
			long intentosDesdeReporte = 0;

			for (long nonce = nonceInicio; nonce <= CifradoSha256ProtocoloBitcoin.MAX_NONCE; nonce++) {
				if (cancelarMinado.get()) {
					final long nDetenido = nonce;
					SwingUtilities.invokeLater(() -> labelEstado.setText(
							"Estado: Minado detenido en nonce " + nDetenido + " (0x" + Binario.uint32AHex(nDetenido) + ")."));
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
						labelEstado.setText("Estado: ¡BLOQUE EXTRAIDO! Nonce = " + nonceEncontrado
								+ " (0x" + Binario.uint32AHex(nonceEncontrado) + ")");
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
						labelVelocidad.setText(String.format("Velocidad: %.0f Hash/s | %.0f Doble Hash/s",
								dobleHashPorSeg * 2.0, dobleHashPorSeg));
					});
					ultimoReporte = ahora;
					intentosDesdeReporte = 0;
				}
			}

			SwingUtilities.invokeLater(() -> labelEstado.setText(
					"Estado: Se agoto el rango completo de nonce (0..0xFFFFFFFF) sin encontrar solucion."));
		} finally {
			minando.set(false);
			SwingUtilities.invokeLater(() -> {
				btnMinar.setEnabled(true);
				btnVerificar.setEnabled(true);
				btnDetener.setEnabled(false);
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
		labelEstado.setText("Estado: " + mensaje);
	}

}
