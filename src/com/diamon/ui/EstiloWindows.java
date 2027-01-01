package com.diamon.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;

/**
 * Sistema de diseno estilo Windows 11 Fluent (claro, limpio y nativo en Java Swing sin dependencias externas).
 */
public final class EstiloWindows {

	private EstiloWindows() {
	}

	// Superficies Windows 11 Light
	public static final Color FONDO_APP = new Color(243, 244, 247);
	public static final Color FONDO_SIDEBAR = new Color(235, 238, 244);
	public static final Color FONDO_TARJETA = Color.WHITE;
	public static final Color FONDO_SUTIL = new Color(248, 249, 252);
	public static final Color FONDO_CONSOLA = new Color(22, 27, 34);

	// Bordes
	public static final Color BORDE_SUAVE = new Color(222, 226, 234);
	public static final Color BORDE_CAMPO = new Color(204, 210, 220);
	public static final Color BORDE_SIDEBAR = new Color(214, 220, 230);

	// Acentos
	public static final Color ACENTO_WINDOWS = new Color(0, 103, 192);
	public static final Color ACENTO_WINDOWS_HOVER = new Color(0, 90, 168);
	public static final Color ACENTO_WINDOWS_PRESS = new Color(0, 74, 140);
	public static final Color ACENTO_BTC = new Color(247, 147, 26);

	// Texto
	public static final Color TEXTO_PRIMARIO = new Color(26, 32, 44);
	public static final Color TEXTO_SECUNDARIO = new Color(86, 98, 116);
	public static final Color TEXTO_MUTED = new Color(118, 128, 144);

	// Estados semanticos
	public static final Color OK_BG = new Color(233, 247, 239);
	public static final Color OK_FG = new Color(20, 108, 67);
	public static final Color OK_BR = new Color(138, 211, 169);

	public static final Color ERR_BG = new Color(253, 237, 237);
	public static final Color ERR_FG = new Color(180, 35, 24);
	public static final Color ERR_BR = new Color(241, 154, 149);

	public static final Color INFO_BG = new Color(232, 243, 255);
	public static final Color INFO_FG = new Color(11, 83, 148);
	public static final Color INFO_BR = new Color(144, 194, 248);

	public static final Color WARN_BG = new Color(255, 247, 230);
	public static final Color WARN_FG = new Color(146, 64, 14);
	public static final Color WARN_BR = new Color(252, 211, 122);

	public static final Color NEUTRO_BG = new Color(244, 246, 249);
	public static final Color NEUTRO_FG = new Color(55, 65, 81);
	public static final Color NEUTRO_BR = new Color(210, 216, 226);

	// Colores de los 6 segmentos de la cabecera Bitcoin (80 bytes)
	public static final Color SEG_VER_BG = new Color(219, 234, 254);
	public static final Color SEG_VER_FG = new Color(30, 64, 175);

	public static final Color SEG_PREV_BG = new Color(237, 233, 254);
	public static final Color SEG_PREV_FG = new Color(91, 33, 182);

	public static final Color SEG_MERKLE_BG = new Color(204, 251, 241);
	public static final Color SEG_MERKLE_FG = new Color(17, 94, 89);

	public static final Color SEG_TIME_BG = new Color(254, 243, 199);
	public static final Color SEG_TIME_FG = new Color(146, 64, 14);

	public static final Color SEG_BITS_BG = new Color(255, 228, 230);
	public static final Color SEG_BITS_FG = new Color(159, 18, 57);

	public static final Color SEG_NONCE_BG = new Color(209, 250, 229);
	public static final Color SEG_NONCE_FG = new Color(6, 95, 70);

	// Tipografia nativa de Windows
	public static final Font FONT_PAGINA = new Font("Segoe UI", Font.BOLD, 20);
	public static final Font FONT_PAGINA_SUB = new Font("Segoe UI", Font.PLAIN, 12);
	public static final Font FONT_SECCION = new Font("Segoe UI", Font.BOLD, 13);
	public static final Font FONT_LABEL = new Font("Segoe UI", Font.PLAIN, 12);
	public static final Font FONT_LABEL_BOLD = new Font("Segoe UI", Font.BOLD, 12);
	public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 11);
	public static final Font FONT_SMALL_BOLD = new Font("Segoe UI", Font.BOLD, 11);
	public static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 12);
	public static final Font FONT_MONO_BOLD = new Font("Consolas", Font.BOLD, 12);
	public static final Font FONT_MONO_SMALL = new Font("Consolas", Font.PLAIN, 11);
	public static final Font FONT_METRICA = new Font("Segoe UI", Font.BOLD, 18);

	public static void copiarAlPortapapeles(String texto) {
		if (texto != null && !texto.isEmpty()) {
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(texto), null);
		}
	}

	/**
	 * Agrupa una cadena hexadecimal en pares de bytes separados por espacios (ej. "02000000" -> "02 00 00 00").
	 */
	public static String agruparBytesHex(String hex) {
		if (hex == null || hex.isEmpty()) {
			return "";
		}
		StringBuilder sb = new StringBuilder(hex.length() + hex.length() / 2);
		for (int i = 0; i < hex.length(); i += 2) {
			if (i > 0) {
				sb.append(' ');
			}
			sb.append(hex.charAt(i));
			if (i + 1 < hex.length()) {
				sb.append(hex.charAt(i + 1));
			}
		}
		return sb.toString();
	}

	public static String escaparHtml(String texto) {
		if (texto == null) {
			return "";
		}
		return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	/**
	 * Panel scrollable que siempre ajusta su ancho al viewport del JScrollPane
	 * evitando desbordamientos horizontales y recortes en los bordes.
	 */
	public static class PanelPaginaScrollable extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;

		public PanelPaginaScrollable(java.awt.LayoutManager layout) {
			super(layout);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
			return 20;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
			return 80;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	/**
	 * Crea un parrafo de texto adaptable que hace salto de linea automatico sin recortes.
	 */
	public static JTextArea crearTextoMultilinea(String texto, Font fuente, Color color) {
		JTextArea area = new JTextArea(texto);
		area.setFont(fuente);
		area.setForeground(color);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setBorder(null);
		return area;
	}

	/**
	 * Encabezado limpio para cada pagina/vista.
	 */
	public static JPanel crearEncabezadoPagina(String titulo, String subtitulo, JComponent derecha) {
		JPanel header = new JPanel(new BorderLayout(14, 0));
		header.setOpaque(false);
		header.setBorder(new EmptyBorder(0, 0, 10, 0));

		JPanel izq = new JPanel(new BorderLayout(0, 2));
		izq.setOpaque(false);

		JLabel lblTitulo = new JLabel(titulo);
		lblTitulo.setFont(FONT_PAGINA);
		lblTitulo.setForeground(TEXTO_PRIMARIO);
		izq.add(lblTitulo, BorderLayout.NORTH);

		if (subtitulo != null && !subtitulo.isEmpty()) {
			JTextArea lblSub = crearTextoMultilinea(subtitulo, FONT_PAGINA_SUB, TEXTO_SECUNDARIO);
			izq.add(lblSub, BorderLayout.CENTER);
		}

		header.add(izq, BorderLayout.CENTER);
		if (derecha != null) {
			JPanel wrapDer = new JPanel(new BorderLayout());
			wrapDer.setOpaque(false);
			wrapDer.add(derecha, BorderLayout.NORTH);
			header.add(wrapDer, BorderLayout.EAST);
		}
		return header;
	}

	/**
	 * Tarjeta blanca redondeada estilo Windows 11.
	 */
	public static class Tarjeta extends JPanel {
		private static final long serialVersionUID = 1L;
		private final Color fondo;
		private final Color borde;
		private final int radio;

		public Tarjeta(String titulo, String subtitulo) {
			this(titulo, subtitulo, FONDO_TARJETA, BORDE_SUAVE, 10);
		}

		public Tarjeta(String titulo, String subtitulo, Color fondo, Color borde, int radio) {
			super(new BorderLayout(0, 8));
			this.fondo = fondo;
			this.borde = borde;
			this.radio = radio;
			setOpaque(false);
			setBorder(new EmptyBorder(12, 16, 12, 16));

			if (titulo != null && !titulo.isEmpty()) {
				JPanel cabecera = new JPanel(new BorderLayout(0, 2));
				cabecera.setOpaque(false);
				cabecera.setBorder(new CompoundBorder(
						BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(236, 239, 244)),
						new EmptyBorder(0, 0, 7, 0)));

				JLabel lblTit = new JLabel(titulo);
				lblTit.setFont(FONT_SECCION);
				lblTit.setForeground(TEXTO_PRIMARIO);
				cabecera.add(lblTit, BorderLayout.NORTH);

				if (subtitulo != null && !subtitulo.isEmpty()) {
					JTextArea lblSub = crearTextoMultilinea(subtitulo, FONT_SMALL, TEXTO_SECUNDARIO);
					cabecera.add(lblSub, BorderLayout.CENTER);
				}
				add(cabecera, BorderLayout.NORTH);
			}
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(fondo);
			g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radio, radio);
			g2.setColor(borde);
			g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radio, radio);
			g2.dispose();
			super.paintComponent(g);
		}
	}

	public enum TipoBoton {
		PRIMARIO, SECUNDARIO, PELIGRO, SUTIL
	}

	/**
	 * Boton redondeado estilo Windows 11 con estados hover, presionado y activo.
	 */
	public static class BotonFluent extends JButton {
		private static final long serialVersionUID = 1L;
		private TipoBoton tipo;
		private boolean hover;
		private boolean pressed;

		public BotonFluent(String texto, TipoBoton tipo) {
			super(texto);
			this.tipo = tipo;
			setFont(tipo == TipoBoton.PRIMARIO ? FONT_LABEL_BOLD : FONT_LABEL);
			setFocusPainted(false);
			setBorderPainted(false);
			setContentAreaFilled(false);
			setOpaque(false);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			setMargin(new Insets(5, 12, 5, 12));

			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseEntered(MouseEvent e) {
					hover = true;
					repaint();
				}

				@Override
				public void mouseExited(MouseEvent e) {
					hover = false;
					pressed = false;
					repaint();
				}

				@Override
				public void mousePressed(MouseEvent e) {
					pressed = true;
					repaint();
				}

				@Override
				public void mouseReleased(MouseEvent e) {
					pressed = false;
					repaint();
				}
			});
		}

		public void setTipo(TipoBoton tipo) {
			this.tipo = tipo;
			setFont(tipo == TipoBoton.PRIMARIO ? FONT_LABEL_BOLD : FONT_LABEL);
			repaint();
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension d = super.getPreferredSize();
			return new Dimension(Math.max(d.width, 64), Math.max(d.height, 30));
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);

			Color bg;
			Color fg;
			Color border = null;

			if (!isEnabled()) {
				bg = new Color(236, 239, 244);
				fg = new Color(156, 163, 175);
				border = BORDE_SUAVE;
			} else if (tipo == TipoBoton.PRIMARIO) {
				bg = pressed ? ACENTO_WINDOWS_PRESS : (hover ? ACENTO_WINDOWS_HOVER : ACENTO_WINDOWS);
				fg = Color.WHITE;
			} else if (tipo == TipoBoton.PELIGRO) {
				bg = pressed ? new Color(153, 27, 27) : (hover ? new Color(185, 28, 28) : new Color(211, 47, 47));
				fg = Color.WHITE;
			} else if (tipo == TipoBoton.SUTIL) {
				bg = pressed ? new Color(224, 230, 238) : (hover ? new Color(235, 239, 245) : new Color(0, 0, 0, 0));
				fg = TEXTO_PRIMARIO;
			} else {
				bg = pressed ? new Color(234, 238, 244) : (hover ? new Color(246, 248, 251) : Color.WHITE);
				fg = TEXTO_PRIMARIO;
				border = hover ? new Color(172, 182, 196) : BORDE_CAMPO;
			}

			g2.setColor(bg);
			g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 7, 7);
			if (border != null) {
				g2.setColor(border);
				g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 7, 7);
			}

			g2.setFont(getFont());
			g2.setColor(fg);
			FontMetrics fm = g2.getFontMetrics();
			String text = getText();
			int tx = (getWidth() - fm.stringWidth(text)) / 2;
			int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
			g2.drawString(text, tx, ty);
			g2.dispose();
		}
	}

	/**
	 * Pequeno boton circular "?" para ayuda contextual academica.
	 */
	public static class BotonAyuda extends JButton {
		private static final long serialVersionUID = 1L;
		private boolean hover;

		public BotonAyuda(String tooltip) {
			super("?");
			setToolTipText(tooltip);
			setFont(new Font("Segoe UI", Font.BOLD, 11));
			setFocusPainted(false);
			setBorderPainted(false);
			setContentAreaFilled(false);
			setOpaque(false);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			setPreferredSize(new Dimension(20, 20));
			setMinimumSize(new Dimension(20, 20));
			setMaximumSize(new Dimension(20, 20));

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

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(hover ? ACENTO_WINDOWS : new Color(224, 232, 242));
			g2.fillOval(1, 1, getWidth() - 2, getHeight() - 2);
			g2.setColor(hover ? Color.WHITE : ACENTO_WINDOWS);
			g2.setFont(getFont());
			FontMetrics fm = g2.getFontMetrics();
			String s = "?";
			int tx = (getWidth() - fm.stringWidth(s)) / 2;
			int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
			g2.drawString(s, tx, ty);
			g2.dispose();
		}
	}

	/**
	 * Campo de texto limpio estilo Windows 11 con borde redondeado y resaltado de foco.
	 */
	public static class CampoTextoFluent extends JTextField {
		private static final long serialVersionUID = 1L;
		private boolean enfocado;

		public CampoTextoFluent(int columnas, boolean monoespaciado) {
			super(columnas);
			setFont(monoespaciado ? FONT_MONO : FONT_LABEL);
			setForeground(TEXTO_PRIMARIO);
			setBackground(Color.WHITE);
			setOpaque(false);
			setBorder(new EmptyBorder(5, 9, 5, 9));

			addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent e) {
					enfocado = true;
					repaint();
				}

				@Override
				public void focusLost(FocusEvent e) {
					enfocado = false;
					repaint();
				}
			});
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			Color fondo = !isEnabled() ? new Color(242, 244, 248) : (isEditable() ? Color.WHITE : FONDO_SUTIL);
			g2.setColor(fondo);
			g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 6, 6);
			g2.dispose();
			super.paintComponent(g);
		}

		@Override
		protected void paintBorder(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			if (enfocado && isEditable() && isEnabled()) {
				g2.setColor(ACENTO_WINDOWS);
				g2.setStroke(new BasicStroke(1.6f));
				g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 6, 6);
			} else {
				g2.setColor(BORDE_CAMPO);
				g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 6, 6);
			}
			g2.dispose();
		}
	}

	/**
	 * Etiqueta tipo "pildora" coloreada para los segmentos de la cabecera de 80 bytes.
	 */
	public static class EtiquetaPildora extends JLabel {
		private static final long serialVersionUID = 1L;
		private final Color fondo;

		public EtiquetaPildora(String texto, Color fondo, Color textoColor) {
			super(texto);
			this.fondo = fondo;
			setFont(FONT_SMALL_BOLD);
			setForeground(textoColor);
			setOpaque(false);
			setBorder(new EmptyBorder(3, 8, 3, 8));
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(fondo);
			g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
			g2.dispose();
			super.paintComponent(g);
		}
	}

	public enum TipoEstado {
		NEUTRO, INFO, OK, WARN, ERROR
	}

	/**
	 * Banner de estado redondeado con icono vectorial nitido (sin glifos faltantes) y texto HTML adaptable.
	 */
	public static class BannerEstado extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JLabel tituloLbl;
		private final JTextArea detalleArea;
		private final IconoEstado icono;
		private Color bg = NEUTRO_BG;
		private Color br = NEUTRO_BR;

		public BannerEstado() {
			super(new BorderLayout(10, 0));
			setOpaque(false);
			setBorder(new EmptyBorder(9, 12, 9, 12));

			icono = new IconoEstado();
			JPanel textos = new JPanel(new BorderLayout(0, 2));
			textos.setOpaque(false);

			tituloLbl = new JLabel("Listo");
			tituloLbl.setFont(FONT_LABEL_BOLD);
			tituloLbl.setForeground(NEUTRO_FG);

			detalleArea = crearTextoMultilinea(" ", FONT_SMALL, TEXTO_SECUNDARIO);

			textos.add(tituloLbl, BorderLayout.NORTH);
			textos.add(detalleArea, BorderLayout.CENTER);

			add(icono, BorderLayout.WEST);
			add(textos, BorderLayout.CENTER);
		}

		public void setEstado(TipoEstado tipo, String titulo, String detalle) {
			Color fg;
			switch (tipo) {
				case OK:
					bg = OK_BG;
					fg = OK_FG;
					br = OK_BR;
					break;
				case ERROR:
					bg = ERR_BG;
					fg = ERR_FG;
					br = ERR_BR;
					break;
				case WARN:
					bg = WARN_BG;
					fg = WARN_FG;
					br = WARN_BR;
					break;
				case INFO:
					bg = INFO_BG;
					fg = INFO_FG;
					br = INFO_BR;
					break;
				default:
					bg = NEUTRO_BG;
					fg = NEUTRO_FG;
					br = NEUTRO_BR;
					break;
			}
			icono.setTipo(tipo, fg);
			tituloLbl.setText(titulo);
			tituloLbl.setForeground(fg);
			if (detalle != null && !detalle.isEmpty()) {
				detalleArea.setVisible(true);
				detalleArea.setText(detalle);
				detalleArea.setForeground(fg);
			} else {
				detalleArea.setVisible(false);
			}
			revalidate();
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(bg);
			g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
			g2.setColor(br);
			g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
			g2.dispose();
			super.paintComponent(g);
		}
	}

	private static final class IconoEstado extends JPanel {
		private static final long serialVersionUID = 1L;
		private TipoEstado tipo = TipoEstado.NEUTRO;
		private Color color = NEUTRO_FG;

		IconoEstado() {
			setOpaque(false);
			setPreferredSize(new Dimension(22, 22));
		}

		void setTipo(TipoEstado tipo, Color color) {
			this.tipo = tipo;
			this.color = color;
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			int y = Math.max(0, (getHeight() - 20) / 2);
			g2.setColor(color);
			g2.fillOval(1, y, 20, 20);

			g2.setColor(Color.WHITE);
			g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			if (tipo == TipoEstado.OK) {
				g2.drawLine(6, y + 10, 9, y + 13);
				g2.drawLine(9, y + 13, 15, y + 7);
			} else if (tipo == TipoEstado.ERROR) {
				g2.drawLine(7, y + 6, 15, y + 14);
				g2.drawLine(15, y + 6, 7, y + 14);
			} else if (tipo == TipoEstado.WARN) {
				g2.drawLine(11, y + 5, 11, y + 11);
				g2.fillOval(10, y + 14, 2, 2);
			} else {
				g2.fillOval(10, y + 5, 2, 2);
				g2.drawLine(11, y + 9, 11, y + 15);
			}
			g2.dispose();
		}
	}

}
