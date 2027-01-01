package com.diamon.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import com.diamon.bitcoin.BloqueBitcoin;
import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin;
import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin.ResultadoVerificacion;
import com.diamon.ui.EstiloWindows.BannerEstado;
import com.diamon.ui.EstiloWindows.BotonFluent;
import com.diamon.ui.EstiloWindows.CampoTextoFluent;
import com.diamon.ui.EstiloWindows.PanelPaginaScrollable;
import com.diamon.ui.EstiloWindows.Tarjeta;
import com.diamon.ui.EstiloWindows.TipoBoton;
import com.diamon.ui.EstiloWindows.TipoEstado;
import com.diamon.utilidad.Binario;

/**
 * Vista 2: Laboratorio de Minado, Nonce y Efecto Avalancha.
 * Equivalente interactivo en Java al bucle Python del blog de Ken Shirriff (righto.com).
 */
public class PanelMinado extends PanelPaginaScrollable {

	private static final long serialVersionUID = 1L;

	private final CifradoSha256ProtocoloBitcoin cifrado;
	private final Consumer<String> onMensajeBarra;
	private final Consumer<Long> onNonceEncontradoEnviarVerificador;

	private BloqueBitcoin bloqueActual;

	private JLabel lblResumenBloque;
	private JLabel lblTargetResumen;

	// Controles de Nonce y efecto avalancha
	private CampoTextoFluent nonceDecField;
	private CampoTextoFluent nonceHexField;
	private CampoTextoFluent hashPasoField;
	private BannerEstado bannerAvalancha;

	// Metricas en vivo
	private JLabel valNonceActual;
	private JLabel valIntentos;
	private JLabel valVelocidad;
	private JProgressBar progreso;
	private BotonFluent btnMinar;
	private BotonFluent btnDetener;
	private BotonFluent btnEnviarVerificador;
	private BannerEstado bannerMinado;
	private JTextArea consola;

	private final AtomicBoolean minando = new AtomicBoolean(false);
	private final AtomicBoolean cancelar = new AtomicBoolean(false);
	private Thread hilo;
	private long ultimoNonceEncontrado = -1;

	public PanelMinado(CifradoSha256ProtocoloBitcoin cifrado, Consumer<String> onMensajeBarra,
			Consumer<Long> onNonceEncontradoEnviarVerificador) {
		super(new BorderLayout(0, 10));
		this.cifrado = cifrado;
		this.onMensajeBarra = onMensajeBarra;
		this.onNonceEncontradoEnviarVerificador = onNonceEncontradoEnviarVerificador;

		setOpaque(false);
		setBorder(new EmptyBorder(16, 20, 16, 20));
		construirUI();
	}

	private void construirUI() {
		add(EstiloWindows.crearEncabezadoPagina(
				"Laboratorio de Minado, Nonce y Efecto Avalancha",
				"Experimenta el bucle real de Proof of Work de Bitcoin (equivalente en Java al script Python de Ken Shirriff en righto.com).",
				null), BorderLayout.NORTH);

		JPanel cuerpo = new JPanel(new GridBagLayout());
		cuerpo.setOpaque(false);
		GridBagConstraints gc = new GridBagConstraints();
		gc.gridx = 0;
		gc.weightx = 1.0;
		gc.fill = GridBagConstraints.HORIZONTAL;
		gc.insets = new Insets(0, 0, 10, 0);

		gc.gridy = 0;
		cuerpo.add(crearTarjetaContexto(), gc);

		gc.gridy = 1;
		cuerpo.add(crearTarjetaAvalancha(), gc);

		gc.gridy = 2;
		gc.insets = new Insets(0, 0, 0, 0);
		cuerpo.add(crearTarjetaMinador(), gc);

		add(cuerpo, BorderLayout.CENTER);
	}

	private JPanel crearTarjetaContexto() {
		Tarjeta tarjeta = new Tarjeta(
				"\u00BFQu\u00E9 es el Nonce y c\u00F3mo se extrae un bloque?",
				"El minero mantiene fijos los primeros 76 bytes de la cabecera y solo var\u00EDa los \u00FAltimos 4 bytes (Nonce: 0 a 4,294,967,295) buscando SHA256(SHA256(cabecera)) < Target.");

		JPanel info = new JPanel(new GridLayout(2, 1, 0, 4));
		info.setOpaque(false);

		lblResumenBloque = new JLabel("Bloque activo: -");
		lblResumenBloque.setFont(EstiloWindows.FONT_LABEL_BOLD);
		lblResumenBloque.setForeground(EstiloWindows.TEXTO_PRIMARIO);

		lblTargetResumen = new JLabel("Target a vencer: -");
		lblTargetResumen.setFont(EstiloWindows.FONT_MONO_SMALL);
		lblTargetResumen.setForeground(EstiloWindows.TEXTO_SECUNDARIO);

		info.add(lblResumenBloque);
		info.add(lblTargetResumen);
		tarjeta.add(info, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearTarjetaAvalancha() {
		Tarjeta tarjeta = new Tarjeta(
				"Efecto Avalancha: prueba cambiar el Nonce en +1 o \u22121",
				"Cambiar una sola unidad en el Nonce altera por completo los 256 bits del Doble SHA-256. Por eso minar es una loter\u00EDa criptogr\u00E1fica sin atajos.");

		JPanel grid = new JPanel(new GridBagLayout());
		grid.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(4, 4, 4, 4);
		c.fill = GridBagConstraints.HORIZONTAL;

		nonceDecField = new CampoTextoFluent(12, true);
		nonceHexField = new CampoTextoFluent(9, true);
		hashPasoField = new CampoTextoFluent(40, true);
		hashPasoField.setEditable(false);
		hashPasoField.setFont(EstiloWindows.FONT_MONO_BOLD);

		BotonFluent btnMenos = new BotonFluent("Nonce \u2212 1", TipoBoton.SECUNDARIO);
		BotonFluent btnMas = new BotonFluent("Nonce + 1", TipoBoton.SECUNDARIO);
		BotonFluent btnProbar = new BotonFluent("Evaluar", TipoBoton.SECUNDARIO);
		BotonFluent btnCercaReal = new BotonFluent("Poner Nonce Real \u2212 50,000", TipoBoton.PRIMARIO);

		btnMenos.addActionListener(e -> ajustarNonce(-1));
		btnMas.addActionListener(e -> ajustarNonce(1));
		btnProbar.addActionListener(e -> evaluarNonceDesdeTexto(true));
		btnCercaReal.addActionListener(e -> ponerCercaDelReal());

		JPanel filaControles = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
		filaControles.setOpaque(false);
		JLabel lDec = new JLabel("Nonce (dec):");
		lDec.setFont(EstiloWindows.FONT_LABEL_BOLD);
		JLabel lHex = new JLabel("Hex (4B):");
		lHex.setFont(EstiloWindows.FONT_LABEL_BOLD);
		nonceDecField.setPreferredSize(new Dimension(118, 28));
		nonceHexField.setPreferredSize(new Dimension(88, 28));

		filaControles.add(lDec);
		filaControles.add(nonceDecField);
		filaControles.add(lHex);
		filaControles.add(nonceHexField);
		filaControles.add(btnMenos);
		filaControles.add(btnMas);
		filaControles.add(btnProbar);
		filaControles.add(btnCercaReal);

		c.gridx = 0;
		c.gridy = 0;
		c.gridwidth = 2;
		c.weightx = 1.0;
		grid.add(filaControles, c);

		c.gridy = 1;
		c.gridwidth = 1;
		c.weightx = 0.0;
		JLabel lHash = new JLabel("Doble SHA-256 (Big-Endian):");
		lHash.setFont(EstiloWindows.FONT_LABEL_BOLD);
		grid.add(lHash, c);

		c.gridx = 1;
		c.weightx = 1.0;
		grid.add(hashPasoField, c);

		bannerAvalancha = new BannerEstado();
		c.gridx = 0;
		c.gridy = 2;
		c.gridwidth = 2;
		c.weightx = 1.0;
		grid.add(bannerAvalancha, c);

		tarjeta.add(grid, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearTarjetaMinador() {
		Tarjeta tarjeta = new Tarjeta(
				"Bucle de Extracci\u00F3n en Vivo (CPU Java)",
				"Pulsa \"Poner Nonce Real \u2212 50,000\" y luego \"Iniciar Minado\" para ver c\u00F3mo tu PC encuentra el bloque real de Bitcoin en ~50\u2013100 ms.");

		JPanel cuerpo = new JPanel(new BorderLayout(0, 10));
		cuerpo.setOpaque(false);

		JPanel superior = new JPanel(new BorderLayout(0, 8));
		superior.setOpaque(false);

		JPanel acciones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		acciones.setOpaque(false);

		btnMinar = new BotonFluent("Iniciar Minado", TipoBoton.PRIMARIO);
		btnDetener = new BotonFluent("Detener", TipoBoton.PELIGRO);
		btnDetener.setEnabled(false);
		btnEnviarVerificador = new BotonFluent("Ver Nonce en Verificador", TipoBoton.SECUNDARIO);
		btnEnviarVerificador.setEnabled(false);

		progreso = new JProgressBar();
		progreso.setPreferredSize(new Dimension(170, 12));
		progreso.setVisible(false);

		btnMinar.addActionListener(e -> iniciarMinado());
		btnDetener.addActionListener(e -> detenerMinado());
		btnEnviarVerificador.addActionListener(e -> {
			if (ultimoNonceEncontrado >= 0) {
				onNonceEncontradoEnviarVerificador.accept(ultimoNonceEncontrado);
			}
		});

		acciones.add(btnMinar);
		acciones.add(btnDetener);
		acciones.add(btnEnviarVerificador);
		acciones.add(progreso);

		JPanel metricas = new JPanel(new GridLayout(1, 3, 10, 0));
		metricas.setOpaque(false);

		valNonceActual = new JLabel("-");
		valIntentos = new JLabel("0");
		valVelocidad = new JLabel("0 kH/s");

		metricas.add(crearTileMetrica("Nonce actual", valNonceActual));
		metricas.add(crearTileMetrica("Intentos (Doble SHA-256)", valIntentos));
		metricas.add(crearTileMetrica("Rendimiento", valVelocidad));

		bannerMinado = new BannerEstado();
		bannerMinado.setEstado(TipoEstado.NEUTRO,
				"Minador en espera",
				"Nota acad\u00E9mica: en la red real actual se requieren ~10^23 hashes por bloque (imposible en CPU), pero partiendo cerca del nonce real puedes comprobar exactamente c\u00F3mo funciona el algoritmo.");

		superior.add(acciones, BorderLayout.NORTH);
		superior.add(metricas, BorderLayout.CENTER);
		superior.add(bannerMinado, BorderLayout.SOUTH);

		consola = new JTextArea(6, 40);
		consola.setEditable(false);
		consola.setFont(EstiloWindows.FONT_MONO_SMALL);
		consola.setBackground(EstiloWindows.FONDO_CONSOLA);
		consola.setForeground(new Color(210, 224, 240));
		consola.setBorder(new EmptyBorder(8, 10, 8, 10));
		consola.setText("# Consola del minador (equivalente al bucle Python de righto.com)\n");

		JScrollPane scrollConsola = new JScrollPane(consola);
		scrollConsola.setBorder(BorderFactory.createLineBorder(EstiloWindows.BORDE_SUAVE, 1, true));
		scrollConsola.setPreferredSize(new Dimension(0, 140));
		scrollConsola.setMinimumSize(new Dimension(0, 120));

		cuerpo.add(superior, BorderLayout.NORTH);
		cuerpo.add(scrollConsola, BorderLayout.CENTER);
		tarjeta.add(cuerpo, BorderLayout.CENTER);
		return tarjeta;
	}

	private JPanel crearTileMetrica(String titulo, JLabel valorLabel) {
		Tarjeta tile = new Tarjeta(null, null, EstiloWindows.FONDO_SUTIL, EstiloWindows.BORDE_SUAVE, 8);
		tile.setBorder(new EmptyBorder(8, 12, 8, 12));

		JLabel lblTit = new JLabel(titulo);
		lblTit.setFont(EstiloWindows.FONT_SMALL);
		lblTit.setForeground(EstiloWindows.TEXTO_SECUNDARIO);

		valorLabel.setFont(EstiloWindows.FONT_METRICA);
		valorLabel.setForeground(EstiloWindows.TEXTO_PRIMARIO);

		tile.add(lblTit, BorderLayout.NORTH);
		tile.add(valorLabel, BorderLayout.CENTER);
		return tile;
	}

	public void sincronizarBloque(BloqueBitcoin bloque) {
		detenerMinado();
		this.bloqueActual = bloque;
		lblResumenBloque.setText(String.format("Bloque activo: %s  \u00B7  Bits: 0x%s  \u00B7  Nonce cargado: %,d (0x%s)",
				bloque.nombre, bloque.getBitsHex(), bloque.nonce, bloque.getNonceHex()));
		lblTargetResumen.setText("Target a vencer: " + cifrado.getBinario().obtenerObjetivoDeDificultad(bloque.getBitsHex()));

		nonceDecField.setText(Long.toString(bloque.nonce));
		nonceHexField.setText(bloque.getNonceHex());
		evaluarNonce(bloque.nonce);
	}

	private void ponerCercaDelReal() {
		if (bloqueActual == null) {
			return;
		}
		detenerMinado();
		long cercano = Math.max(0L, bloqueActual.nonce - 50_000L);
		nonceDecField.setText(Long.toString(cercano));
		nonceHexField.setText(Binario.uint32AHex(cercano));
		evaluarNonce(cercano);
		onMensajeBarra.accept("Nonce colocado 50,000 intentos antes del nonce real. Pulsa \"Iniciar Minado\".");
	}

	private void ajustarNonce(long delta) {
		try {
			long actual = Long.parseUnsignedLong(nonceDecField.getText().trim());
			long nuevo = Math.max(0L, Math.min(CifradoSha256ProtocoloBitcoin.MAX_NONCE, actual + delta));
			nonceDecField.setText(Long.toString(nuevo));
			nonceHexField.setText(Binario.uint32AHex(nuevo));
			evaluarNonce(nuevo);
		} catch (Exception ex) {
			onMensajeBarra.accept("Nonce inv\u00E1lido: " + ex.getMessage());
		}
	}

	private void evaluarNonceDesdeTexto(boolean desdeDecimal) {
		try {
			long n;
			if (desdeDecimal && !nonceDecField.getText().trim().isEmpty()) {
				n = Long.parseUnsignedLong(nonceDecField.getText().trim());
				nonceHexField.setText(Binario.uint32AHex(n));
			} else {
				n = cifrado.getBinario().hexadecimalDecimalOchoDigitos4Bytes(nonceHexField.getText());
				nonceDecField.setText(Long.toString(n));
			}
			evaluarNonce(n);
		} catch (Exception ex) {
			bannerAvalancha.setEstado(TipoEstado.ERROR, "Nonce inv\u00E1lido", ex.getMessage());
		}
	}

	private void evaluarNonce(long nonce) {
		if (bloqueActual == null) {
			return;
		}
		try {
			ResultadoVerificacion res = cifrado.inspeccionarCabecera(
					bloqueActual.version, bloqueActual.hashBloqueAnterior, bloqueActual.merkleRoot,
					bloqueActual.marcaDeTiempo, bloqueActual.bits, nonce);

			hashPasoField.setText(res.getHashFinalBEHex());
			valNonceActual.setText(String.format("%,d", nonce));

			if (res.cumpleDificultad) {
				bannerAvalancha.setEstado(TipoEstado.OK,
						"Nonce V\u00C1LIDO (" + res.cerosHexIniciales + " ceros hex iniciales): Hash < Target",
						"Prueba pulsar \"Nonce + 1\" o \"Nonce \u2212 1\" para ver c\u00F3mo desaparecen todos los ceros iniciales al instante (efecto avalancha).");
			} else {
				bannerAvalancha.setEstado(TipoEstado.WARN,
						"Hash >= Target (" + res.cerosHexIniciales + " ceros hex iniciales)",
						"Aunque est\u00E9s a 1 sola unidad del nonce ganador, el hash resultante cambia por completo de forma impredecible.");
			}
		} catch (Exception ex) {
			bannerAvalancha.setEstado(TipoEstado.ERROR, "Error al evaluar", ex.getMessage());
		}
	}

	private void iniciarMinado() {
		if (bloqueActual == null || minando.get()) {
			return;
		}
		final long inicio;
		try {
			inicio = Long.parseUnsignedLong(nonceDecField.getText().trim());
			if (inicio > CifradoSha256ProtocoloBitcoin.MAX_NONCE) {
				throw new IllegalArgumentException("El nonce supera 0xFFFFFFFF (4,294,967,295).");
			}
		} catch (Exception ex) {
			bannerMinado.setEstado(TipoEstado.ERROR, "Nonce inicial inv\u00E1lido", ex.getMessage());
			return;
		}

		final BloqueBitcoin b = bloqueActual;
		cancelar.set(false);
		minando.set(true);
		ultimoNonceEncontrado = -1;
		btnMinar.setEnabled(false);
		btnDetener.setEnabled(true);
		btnEnviarVerificador.setEnabled(false);
		progreso.setIndeterminate(true);
		progreso.setVisible(true);

		consola.setText(String.format("# Iniciando b\u00FAsqueda en %s desde nonce = %,d (0x%s)\n",
				b.nombre, inicio, Binario.uint32AHex(inicio)));
		consola.append("# Target = " + cifrado.getBinario().obtenerObjetivoDeDificultad(b.getBitsHex()) + "\n");

		bannerMinado.setEstado(TipoEstado.INFO,
				"Minando bloque en CPU...",
				"Probando cabeceras de 80 bytes con Doble SHA-256 (comparaci\u00F3n directa de bytes contra Target).");

		hilo = new Thread(() -> ejecutarBucle(b, inicio), "Lab-Minador-BTC");
		hilo.setDaemon(true);
		hilo.start();
	}

	private void ejecutarBucle(BloqueBitcoin b, long inicio) {
		try {
			byte[] cabecera = cifrado.construirCabecera(
					b.version, b.hashBloqueAnterior, b.merkleRoot, b.marcaDeTiempo, b.bits, inicio);
			ByteBuffer buffer = ByteBuffer.wrap(cabecera).order(ByteOrder.LITTLE_ENDIAN);
			byte[] targetBE = Binario.compactBitsATargetBytes(b.bits);
			MessageDigest sha256 = CifradoSha256ProtocoloBitcoin.crearSha256();

			long tInicio = System.nanoTime();
			long tReporte = tInicio;
			long intentos = 0;
			long intentosVentana = 0;

			for (long nonce = inicio; nonce <= CifradoSha256ProtocoloBitcoin.MAX_NONCE; nonce++) {
				if (cancelar.get()) {
					final long n = nonce;
					final long tot = intentos;
					SwingUtilities.invokeLater(() -> {
						valNonceActual.setText(String.format("%,d", n));
						valIntentos.setText(String.format("%,d", tot));
						consola.append(String.format("# Detenido por el usuario en nonce %,d tras %,d intentos.\n", n, tot));
						bannerMinado.setEstado(TipoEstado.NEUTRO, "Minado detenido",
								"Se detuvo en nonce " + n + " (0x" + Binario.uint32AHex(n) + ").");
					});
					return;
				}

				buffer.putInt(76, (int) (nonce & 0xFFFFFFFFL));
				byte[] hashLE = cifrado.dobleSha256(cabecera, sha256);
				intentos++;
				intentosVentana++;

				if (intentos <= 3) {
					final long nLog = nonce;
					final String hLog = Binario.bytesToHex(Binario.invertirBytes(hashLE));
					SwingUtilities.invokeLater(() -> consola.append(
							String.format("nonce=%,12d (0x%s) -> %s\n", nLog, Binario.uint32AHex(nLog), hLog)));
				}

				if (Binario.esHashMenorQueTarget(hashLE, targetBE)) {
					final long nGanador = nonce;
					final long tot = intentos;
					final double ms = (System.nanoTime() - tInicio) / 1_000_000.0;
					final double khs = ms > 0 ? (tot / ms) : 0;
					final String hashHex = Binario.bytesToHex(Binario.invertirBytes(hashLE));
					SwingUtilities.invokeLater(() -> {
						ultimoNonceEncontrado = nGanador;
						nonceDecField.setText(Long.toString(nGanador));
						nonceHexField.setText(Binario.uint32AHex(nGanador));
						hashPasoField.setText(hashHex);
						valNonceActual.setText(String.format("%,d", nGanador));
						valIntentos.setText(String.format("%,d", tot));
						valVelocidad.setText(String.format("%.1f kH/s", khs));
						btnEnviarVerificador.setEnabled(true);
						consola.append(String.format(">>> \u00A1EXITO! nonce=%,d (0x%s) -> %s\n",
								nGanador, Binario.uint32AHex(nGanador), hashHex));
						consola.append(String.format("# Encontrado en %,d intentos (%.2f ms | %.1f kH/s Doble SHA-256)\n",
								tot, ms, khs));
						bannerMinado.setEstado(TipoEstado.OK,
								String.format("\u00A1BLOQUE EXTRA\u00CDDO! Nonce = %,d (0x%s)",
										nGanador, Binario.uint32AHex(nGanador)),
								String.format("Encontrado tras %,d intentos en %.2f ms (%.1f kH/s Doble SHA-256).",
										tot, ms, khs));
						evaluarNonce(nGanador);
						onMensajeBarra.accept("Bloque extra\u00EDdo con nonce " + nGanador + "!");
					});
					return;
				}

				long ahora = System.nanoTime();
				if (ahora - tReporte >= 200_000_000L) {
					double seg = (ahora - tReporte) / 1_000_000_000.0;
					double khs = (intentosVentana / seg) / 1000.0;
					final long nCur = nonce;
					final long tot = intentos;
					final String muestra = Binario.bytesToHex(Binario.invertirBytes(hashLE));
					SwingUtilities.invokeLater(() -> {
						valNonceActual.setText(String.format("%,d", nCur));
						valIntentos.setText(String.format("%,d", tot));
						valVelocidad.setText(String.format("%.1f kH/s", khs));
						consola.append(String.format("nonce=%,12d (0x%s) -> %s\n", nCur, Binario.uint32AHex(nCur), muestra));
						consola.setCaretPosition(consola.getDocument().getLength());
					});
					tReporte = ahora;
					intentosVentana = 0;
				}
			}

			SwingUtilities.invokeLater(() -> {
				consola.append("# Se agot\u00F3 el espacio de 32 bits (0xFFFFFFFF). En minado real ahora se incrementa el extraNonce en la coinbase.\n");
				bannerMinado.setEstado(TipoEstado.WARN,
						"Espacio de 32 bits del Nonce agotado",
						"Un minero real actualiza el extraNonce en la transacci\u00F3n coinbase (lo que cambia el Merkle Root) o avanza el Timestamp y vuelve a probar desde 0.");
			});
		} finally {
			minando.set(false);
			SwingUtilities.invokeLater(() -> {
				btnMinar.setEnabled(true);
				btnDetener.setEnabled(false);
				progreso.setVisible(false);
			});
		}
	}

	public void detenerMinado() {
		cancelar.set(true);
		Thread t = hilo;
		if (t != null && t.isAlive()) {
			try {
				t.join(1000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

}
