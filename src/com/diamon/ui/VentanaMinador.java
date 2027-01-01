package com.diamon.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;

import com.diamon.bitcoin.ValidacionBloques;
import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin;
import com.diamon.utilidad.FechaBitcoin;

/**
 * Ventana principal estilo Windows 11 con barra de navegacion lateral (Navigation Rail).
 * Organiza la aplicacion en 4 vistas limpias y enfocadas al aprendizaje del protocolo real de Bitcoin:
 *   1) Verificador y Anatomia de 80 Bytes
 *   2) Laboratorio de Minado, Nonce y Efecto Avalancha
 *   3) Reloj Bitcoin (UTC) y Zonas Horarias (Caso Venezuela)
 *   4) Guia Academica del Protocolo (Basada en righto.com)
 */
public class VentanaMinador extends JFrame {

	private static final long serialVersionUID = 4L;

	public static final String VISTA_VERIFICADOR = "VERIFICADOR";
	public static final String VISTA_MINADO = "MINADO";
	public static final String VISTA_RELOJ = "RELOJ";
	public static final String VISTA_GUIA = "GUIA";

	private final CifradoSha256ProtocoloBitcoin cifrado;
	private final FechaBitcoin fechaUtil;

	private final CardLayout cardLayout = new CardLayout();
	private final JPanel panelVistas = new JPanel(cardLayout);
	private final List<BotonNav> botonesNav = new ArrayList<>();

	private PanelVerificador panelVerificador;
	private PanelMinado panelMinado;
	private PanelReloj panelReloj;
	private PanelGuia panelGuia;

	private JLabel lblEstadoBarra;

	public VentanaMinador() {
		this(true);
	}

	public VentanaMinador(boolean mostrarVentana) {
		super("Bitcoin Protocol Lab \u2014 Verificador, Minador y Reloj UTC");

		this.cifrado = new CifradoSha256ProtocoloBitcoin();
		this.fechaUtil = new FechaBitcoin();

		construirShell();

		// Cargar el bloque #286819 del blog de Righto al iniciar
		panelVerificador.cargarBloque(ValidacionBloques.BLOQUES_REALES[2], true);

		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				if (panelMinado != null) {
					panelMinado.detenerMinado();
				}
			}
		});

		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setMinimumSize(new Dimension(1060, 700));
		setSize(1240, 820);
		setLocationRelativeTo(null);
		if (mostrarVentana) {
			setVisible(true);
		}
	}

	private void construirShell() {
		JPanel raiz = new JPanel(new BorderLayout());
		raiz.setBackground(EstiloWindows.FONDO_APP);
		setContentPane(raiz);

		// Crear las 4 vistas conectadas entre si
		panelMinado = new PanelMinado(
				cifrado,
				this::actualizarMensajeBarra,
				nonceEncontrado -> {
					panelVerificador.aplicarNonceDesdeMinador(nonceEncontrado);
					mostrarVista(VISTA_VERIFICADOR);
				});

		panelReloj = new PanelReloj(
				fechaUtil,
				cifrado.getBinario(),
				this::actualizarMensajeBarra,
				ts -> {
					panelVerificador.aplicarTimestampDesdeReloj(ts);
					mostrarVista(VISTA_VERIFICADOR);
				});

		panelVerificador = new PanelVerificador(
				cifrado,
				fechaUtil,
				this::actualizarMensajeBarra,
				bloque -> {
					panelMinado.sincronizarBloque(bloque);
					panelReloj.mostrarTimestamp(bloque.marcaDeTiempo);
				},
				ts -> {
					panelReloj.mostrarTimestamp(ts);
					mostrarVista(VISTA_RELOJ);
				});

		panelGuia = new PanelGuia();

		panelVistas.setBackground(EstiloWindows.FONDO_APP);
		panelVistas.add(envolverConScroll(panelVerificador), VISTA_VERIFICADOR);
		panelVistas.add(envolverConScroll(panelMinado), VISTA_MINADO);
		panelVistas.add(envolverConScroll(panelReloj), VISTA_RELOJ);
		panelVistas.add(panelGuia, VISTA_GUIA);

		raiz.add(crearSidebar(), BorderLayout.WEST);
		raiz.add(panelVistas, BorderLayout.CENTER);
		raiz.add(crearBarraInferior(), BorderLayout.SOUTH);

		mostrarVista(VISTA_VERIFICADOR);
	}

	private JScrollPane envolverConScroll(JPanel panel) {
		JScrollPane sp = new JScrollPane(panel);
		sp.setBorder(BorderFactory.createEmptyBorder());
		sp.getViewport().setBackground(EstiloWindows.FONDO_APP);
		sp.getVerticalScrollBar().setUnitIncrement(16);
		sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		return sp;
	}

	private JPanel crearSidebar() {
		JPanel sidebar = new JPanel(new BorderLayout());
		sidebar.setBackground(EstiloWindows.FONDO_SIDEBAR);
		sidebar.setPreferredSize(new Dimension(232, 0));
		sidebar.setBorder(new CompoundBorder(
				BorderFactory.createMatteBorder(0, 0, 0, 1, EstiloWindows.BORDE_SIDEBAR),
				new EmptyBorder(16, 12, 14, 12)));

		// Marca superior
		JPanel marca = new JPanel(new BorderLayout(10, 0));
		marca.setOpaque(false);
		marca.setBorder(new EmptyBorder(2, 6, 18, 6));

		JPanel iconoBtc = new JPanel() {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				super.paintComponent(g);
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(EstiloWindows.ACENTO_BTC);
				g2.fillOval(0, 1, 36, 36);
				g2.setColor(Color.WHITE);
				g2.setFont(new Font("Segoe UI", Font.BOLD, 21));
				FontMetrics fm = g2.getFontMetrics();
				String sym = "\u20BF";
				int x = (36 - fm.stringWidth(sym)) / 2;
				int y = 1 + (36 - fm.getHeight()) / 2 + fm.getAscent();
				g2.drawString(sym, x, y);
				g2.dispose();
			}
		};
		iconoBtc.setOpaque(false);
		iconoBtc.setPreferredSize(new Dimension(38, 38));

		JPanel textosMarca = new JPanel(new BorderLayout(0, 1));
		textosMarca.setOpaque(false);
		JLabel lblApp = new JLabel("Bitcoin Lab");
		lblApp.setFont(new Font("Segoe UI", Font.BOLD, 16));
		lblApp.setForeground(EstiloWindows.TEXTO_PRIMARIO);
		JLabel lblSub = new JLabel("Protocolo Real \u00B7 80B");
		lblSub.setFont(EstiloWindows.FONT_SMALL);
		lblSub.setForeground(EstiloWindows.TEXTO_SECUNDARIO);
		textosMarca.add(lblApp, BorderLayout.NORTH);
		textosMarca.add(lblSub, BorderLayout.SOUTH);

		marca.add(iconoBtc, BorderLayout.WEST);
		marca.add(textosMarca, BorderLayout.CENTER);
		sidebar.add(marca, BorderLayout.NORTH);

		// Navegacion principal
		JPanel navPanel = new JPanel(new GridBagLayout());
		navPanel.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.weightx = 1.0;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(0, 0, 5, 0);

		JLabel lblSeccion = new JLabel("M\u00D3DULOS");
		lblSeccion.setFont(new Font("Segoe UI", Font.BOLD, 10));
		lblSeccion.setForeground(EstiloWindows.TEXTO_MUTED);
		lblSeccion.setBorder(new EmptyBorder(0, 10, 4, 0));
		c.gridy = 0;
		navPanel.add(lblSeccion, c);

		agregarBotonNav(navPanel, c, 1, VISTA_VERIFICADOR, "Verificador (80 Bytes)", "Cabecera, LE/BE y SHA-256");
		agregarBotonNav(navPanel, c, 2, VISTA_MINADO, "Laboratorio Minado", "Nonce, PoW y Avalancha");
		agregarBotonNav(navPanel, c, 3, VISTA_RELOJ, "Reloj UTC y Venezuela", "Tiempo Unix e IANA");
		agregarBotonNav(navPanel, c, 4, VISTA_GUIA, "Gu\u00EDa del Protocolo", "Basada en righto.com");

		// Relleno vertical
		c.gridy = 5;
		c.weighty = 1.0;
		JPanel espaciador = new JPanel();
		espaciador.setOpaque(false);
		navPanel.add(espaciador, c);

		sidebar.add(navPanel, BorderLayout.CENTER);

		// Pie de sidebar
		JPanel pie = new JPanel(new BorderLayout(0, 2));
		pie.setOpaque(false);
		pie.setBorder(new CompoundBorder(
				BorderFactory.createMatteBorder(1, 0, 0, 0, EstiloWindows.BORDE_SIDEBAR),
				new EmptyBorder(10, 8, 2, 8)));

		JLabel ref1 = new JLabel("Ref: Ken Shirriff (righto.com)");
		ref1.setFont(EstiloWindows.FONT_SMALL_BOLD);
		ref1.setForeground(EstiloWindows.TEXTO_SECUNDARIO);

		JLabel ref2 = new JLabel("Doble SHA-256 \u00B7 UTC / IANA");
		ref2.setFont(EstiloWindows.FONT_SMALL);
		ref2.setForeground(EstiloWindows.TEXTO_MUTED);

		pie.add(ref1, BorderLayout.NORTH);
		pie.add(ref2, BorderLayout.SOUTH);
		sidebar.add(pie, BorderLayout.SOUTH);

		return sidebar;
	}

	private void agregarBotonNav(JPanel navPanel, GridBagConstraints c, int fila, String claveVista, String titulo,
			String descripcion) {
		BotonNav btn = new BotonNav(claveVista, titulo, descripcion);
		btn.addActionListener(e -> mostrarVista(claveVista));
		botonesNav.add(btn);
		c.gridy = fila;
		navPanel.add(btn, c);
	}

	public void mostrarVista(String claveVista) {
		cardLayout.show(panelVistas, claveVista);
		for (BotonNav b : botonesNav) {
			b.setActivo(b.claveVista.equals(claveVista));
		}
	}

	private JPanel crearBarraInferior() {
		JPanel barra = new JPanel(new BorderLayout());
		barra.setBackground(Color.WHITE);
		barra.setBorder(new CompoundBorder(
				BorderFactory.createMatteBorder(1, 0, 0, 0, EstiloWindows.BORDE_SUAVE),
				new EmptyBorder(5, 16, 5, 16)));

		lblEstadoBarra = new JLabel("Listo.");
		lblEstadoBarra.setFont(EstiloWindows.FONT_SMALL);
		lblEstadoBarra.setForeground(EstiloWindows.TEXTO_SECUNDARIO);

		JLabel infoEntorno = new JLabel("Sistema: " + ZoneId.systemDefault().getId()
				+ "  \u00B7  Java " + System.getProperty("java.version"));
		infoEntorno.setFont(EstiloWindows.FONT_SMALL);
		infoEntorno.setForeground(EstiloWindows.TEXTO_MUTED);

		barra.add(lblEstadoBarra, BorderLayout.WEST);
		barra.add(infoEntorno, BorderLayout.EAST);
		return barra;
	}

	private void actualizarMensajeBarra(String mensaje) {
		if (lblEstadoBarra != null) {
			lblEstadoBarra.setText(mensaje);
		}
	}

	/**
	 * Item de navegacion lateral estilo Windows 11 Settings con barra vertical azul activa.
	 */
	private static final class BotonNav extends JButton {
		private static final long serialVersionUID = 1L;
		final String claveVista;
		private final String titulo;
		private final String descripcion;
		private boolean activo;
		private boolean hover;

		BotonNav(String claveVista, String titulo, String descripcion) {
			this.claveVista = claveVista;
			this.titulo = titulo;
			this.descripcion = descripcion;
			setFocusPainted(false);
			setBorderPainted(false);
			setContentAreaFilled(false);
			setOpaque(false);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			setPreferredSize(new Dimension(204, 48));

			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseEntered(MouseEvent e) {
					hover = true;
					repaint();
				}

				@Override
				public void mouseExited(MouseEvent e) {
					hover = false;
					repaint();
				}
			});
		}

		void setActivo(boolean activo) {
			this.activo = activo;
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);

			if (activo) {
				g2.setColor(Color.WHITE);
				g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
				g2.setColor(EstiloWindows.BORDE_SUAVE);
				g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
				// Barra indicadora lateral Windows 11
				g2.setColor(EstiloWindows.ACENTO_WINDOWS);
				g2.fillRoundRect(3, 11, 4, getHeight() - 22, 4, 4);
			} else if (hover) {
				g2.setColor(new Color(224, 229, 238));
				g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
			}

			g2.setFont(activo ? EstiloWindows.FONT_LABEL_BOLD : EstiloWindows.FONT_LABEL);
			g2.setColor(activo ? EstiloWindows.ACENTO_WINDOWS : EstiloWindows.TEXTO_PRIMARIO);
			g2.drawString(titulo, 16, 21);

			g2.setFont(EstiloWindows.FONT_SMALL);
			g2.setColor(EstiloWindows.TEXTO_SECUNDARIO);
			g2.drawString(descripcion, 16, 37);

			g2.dispose();
		}
	}

}
