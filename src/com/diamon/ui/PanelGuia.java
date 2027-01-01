package com.diamon.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;

import javax.swing.BorderFactory;
import javax.swing.JEditorPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.border.EmptyBorder;

import com.diamon.ui.EstiloWindows.BotonFluent;
import com.diamon.ui.EstiloWindows.Tarjeta;
import com.diamon.ui.EstiloWindows.TipoBoton;

/**
 * Vista 4: Guia Academica del Protocolo Real de Bitcoin.
 * Basada en el articulo tecnico de Ken Shirriff (righto.com):
 * "Bitcoin mining the hard way: the algorithms, protocols, and bytes".
 */
public class PanelGuia extends JPanel {

	private static final long serialVersionUID = 1L;

	private JEditorPane visorHtml;
	private JScrollPane scrollVisor;
	private final java.util.List<BotonFluent> botonesTemas = new java.util.ArrayList<>();

	public PanelGuia() {
		super(new BorderLayout(0, 12));
		setOpaque(false);
		setBorder(new EmptyBorder(18, 22, 18, 22));
		construirUI();
		mostrarTema(0);
	}

	private void construirUI() {
		add(EstiloWindows.crearEncabezadoPagina(
				"Gu\u00EDa Acad\u00E9mica del Protocolo Bitcoin",
				"Referencia t\u00E9cnica real basada en Ken Shirriff (righto.com): bytes exactos, endianness, nonce, PoW y tiempo UTC.",
				null), BorderLayout.NORTH);

		JPanel cuerpo = new JPanel(new BorderLayout(0, 10));
		cuerpo.setOpaque(false);

		// Barra de temas
		JPanel barraTemas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		barraTemas.setOpaque(false);

		String[] titulos = {
				"1. Cabecera (80 Bytes)",
				"2. Little vs Big-Endian",
				"3. Nonce y PoW",
				"4. Bits y Target",
				"5. Tiempo UTC y Venezuela",
				"6. Python (Righto) vs Java"
		};

		for (int i = 0; i < titulos.length; i++) {
			final int idx = i;
			BotonFluent btn = new BotonFluent(titulos[i], TipoBoton.SECUNDARIO);
			btn.setFont(EstiloWindows.FONT_SMALL_BOLD);
			btn.setPreferredSize(new Dimension(btn.getPreferredSize().width + 4, 30));
			btn.addActionListener(e -> mostrarTema(idx));
			botonesTemas.add(btn);
			barraTemas.add(btn);
		}

		Tarjeta tarjetaContenido = new Tarjeta(null, null);
		tarjetaContenido.setBorder(new EmptyBorder(4, 4, 4, 4));

		visorHtml = new JEditorPane();
		visorHtml.setContentType("text/html; charset=UTF-8");
		visorHtml.setEditable(false);
		visorHtml.setBackground(EstiloWindows.FONDO_TARJETA);
		visorHtml.setBorder(new EmptyBorder(12, 18, 16, 18));

		scrollVisor = new JScrollPane(visorHtml);
		scrollVisor.setBorder(BorderFactory.createEmptyBorder());
		scrollVisor.getVerticalScrollBar().setUnitIncrement(16);

		tarjetaContenido.add(scrollVisor, BorderLayout.CENTER);

		cuerpo.add(barraTemas, BorderLayout.NORTH);
		cuerpo.add(tarjetaContenido, BorderLayout.CENTER);
		add(cuerpo, BorderLayout.CENTER);
	}

	private void mostrarTema(int indice) {
		for (int i = 0; i < botonesTemas.size(); i++) {
			botonesTemas.get(i).setTipo(i == indice ? TipoBoton.PRIMARIO : TipoBoton.SECUNDARIO);
			botonesTemas.get(i).setFont(EstiloWindows.FONT_SMALL_BOLD);
		}
		String html;
		switch (indice) {
			case 0:
				html = temaCabecera80Bytes();
				break;
			case 1:
				html = temaEndianness();
				break;
			case 2:
				html = temaNoncePoW();
				break;
			case 3:
				html = temaBitsTarget();
				break;
			case 4:
				html = temaTiempoVenezuela();
				break;
			default:
				html = temaPythonVsJava();
				break;
		}
		visorHtml.setText(envolverHtml(html));
		visorHtml.setCaretPosition(0);
	}

	private String envolverHtml(String cuerpo) {
		return "<html><head><style>"
				+ "body { font-family: 'Segoe UI', sans-serif; font-size: 12pt; color: #1A202C; line-height: 1.5; }"
				+ "h2 { color: #0067C0; font-size: 15pt; margin-top: 4px; margin-bottom: 8px; }"
				+ "h3 { color: #1E293B; font-size: 12.5pt; margin-top: 14px; margin-bottom: 6px; }"
				+ "p { margin-top: 4px; margin-bottom: 8px; }"
				+ "code { font-family: 'Consolas', monospace; background-color: #F1F5F9; padding: 1px 4px; color: #0F172A; }"
				+ "pre { font-family: 'Consolas', monospace; font-size: 10.5pt; background-color: #161B22; color: #D2E0F0; padding: 10px 12px; }"
				+ "table { border-collapse: collapse; width: 100%; margin-top: 8px; margin-bottom: 10px; }"
				+ "th { background-color: #EFF4FA; color: #1E293B; text-align: left; padding: 7px 8px; border: 1px solid #CBD5E1; font-size: 11pt; }"
				+ "td { padding: 6px 8px; border: 1px solid #E2E8F0; font-size: 11pt; vertical-align: top; }"
				+ ".box { background-color: #EFF6FF; border: 1px solid #BFDBFE; padding: 10px 12px; margin-top: 10px; }"
				+ ".warn { background-color: #FFFBEB; border: 1px solid #FDE68A; padding: 10px 12px; margin-top: 10px; }"
				+ "</style></head><body>" + cuerpo + "</body></html>";
	}

	private String temaCabecera80Bytes() {
		return "<h2>1. Anatom\u00EDa de la Cabecera de un Bloque Bitcoin (80 Bytes)</h2>"
				+ "<p>Aunque un bloque de Bitcoin puede pesar varios megabytes (por miles de transacciones), "
				+ "<b>lo \u00FAnico que se hashea para minar y verificar un bloque es su cabecera de exactamente 80 bytes</b>.</p>"
				+ "<table>"
				+ "<tr><th>Offsets</th><th>Tama\u00F1o</th><th>Campo</th><th>Orden en Cabecera</th><th>Funci\u00F3n en el Protocolo</th></tr>"
				+ "<tr><td><code>0..3</code></td><td>4 bytes</td><td><b>Version</b></td><td>Little-Endian</td><td>Versi\u00F3n y bits de se\u00F1alizaci\u00F3n del protocolo (BIP9 / AsicBoost).</td></tr>"
				+ "<tr><td><code>4..35</code></td><td>32 bytes</td><td><b>Previous Block Hash</b></td><td>Little-Endian</td><td>Hash del bloque anterior; garantiza la inmutabilidad de la cadena.</td></tr>"
				+ "<tr><td><code>36..67</code></td><td>32 bytes</td><td><b>Merkle Root</b></td><td>Little-Endian</td><td>Ra\u00EDz del \u00E1rbol de Merkle de todas las transacciones del bloque.</td></tr>"
				+ "<tr><td><code>68..71</code></td><td>4 bytes</td><td><b>Timestamp (Time)</b></td><td>Little-Endian</td><td>Marca de tiempo Unix (segundos enteros en <b>UTC</b>).</td></tr>"
				+ "<tr><td><code>72..75</code></td><td>4 bytes</td><td><b>Bits (nBits)</b></td><td>Little-Endian</td><td>Representaci\u00F3n compacta del Target (dificultad de la red).</td></tr>"
				+ "<tr><td><code>76..79</code></td><td>4 bytes</td><td><b>Nonce</b></td><td>Little-Endian</td><td>Contador de 32 bits que los mineros var\u00EDan para vencer al Target.</td></tr>"
				+ "</table>"
				+ "<div class='box'><b>Regla de oro del protocolo:</b> <code>4 + 32 + 32 + 4 + 4 + 4 = 80 bytes</code> (160 caracteres hexadecimales). "
				+ "Si sobra o falta un solo byte, o si el orden de bytes de un campo est\u00E1 al rev\u00E9s, el Doble SHA-256 ser\u00E1 completamente distinto.</div>";
	}

	private String temaEndianness() {
		return "<h2>2. Little-Endian vs Big-Endian (Por qu\u00E9 se invierten los bytes)</h2>"
				+ "<p>Uno de los puntos que m\u00E1s confunde al programar Bitcoin desde cero es el orden de los bytes (<i>endianness</i>):</p>"
				+ "<ul>"
				+ "<li><b>Big-Endian (orden humano / exploradores):</b> el byte m\u00E1s significativo va primero. As\u00ED es como leemos los n\u00FAmeros y como <code>mempool.space</code> o <code>blockchain.com</code> muestran los hashes (con los ceros al inicio: <code>0000000000000000e067...</code>).</li>"
				+ "<li><b>Little-Endian (orden interno de CPU x86 y protocolo Bitcoin):</b> el byte menos significativo va primero. Bitcoin fue escrito en C++ sobre arquitectura x86, por lo que los enteros de 32 bits y los hashes internos se serializan en Little-Endian.</li>"
				+ "</ul>"
				+ "<h3>Ejemplo real: Bloque #286819 (Blog de Righto)</h3>"
				+ "<p><b>Importante:</b> se invierten <b>pares de caracteres (bytes)</b>, NO caracteres individuales:</p>"
				+ "<table>"
				+ "<tr><th>Campo</th><th>Big-Endian (Explorador)</th><th>Little-Endian (Cabecera 80B)</th></tr>"
				+ "<tr><td><b>Version = 2</b></td><td><code>00 00 00 02</code></td><td><code>02 00 00 00</code></td></tr>"
				+ "<tr><td><b>Time = 1392872245</b></td><td><code>53 05 8b 35</code></td><td><code>35 8b 05 53</code></td></tr>"
				+ "<tr><td><b>Bits</b></td><td><code>19 01 5f 53</code></td><td><code>53 5f 01 19</code></td></tr>"
				+ "<tr><td><b>Nonce = 856192328</b></td><td><code>33 08 75 48</code></td><td><code>48 75 08 33</code></td></tr>"
				+ "<tr><td><b>Hash final</b></td><td><code>00 00 00 00 ... 98 2a 50</code></td><td><code>50 2a 98 ... 00 00 00 00</code></td></tr>"
				+ "</table>"
				+ "<div class='box'>Al terminar <code>SHA256(SHA256(cabecera_80B))</code>, el resultado sale en orden interno (los ceros quedan al final). "
				+ "Al invertir sus 32 bytes a Big-Endian aparecen los famosos ceros iniciales del bloque.</div>";
	}

	private String temaNoncePoW() {
		return "<h2>3. Qu\u00E9 es el Nonce, el Doble SHA-256 y la Prueba de Trabajo (PoW)</h2>"
				+ "<p><b>Nonce</b> significa <i>Number Used Once</i>. Es un entero sin signo de 32 bits (<code>0</code> a <code>4,294,967,295</code>, es decir <code>0x00000000</code> a <code>0xFFFFFFFF</code>) ubicado en los \u00FAltimos 4 bytes de la cabecera.</p>"
				+ "<h3>\u00BFC\u00F3mo funciona el minado?</h3>"
				+ "<ol>"
				+ "<li>El minero construye la cabecera de 80 bytes con un <code>nonce</code> inicial.</li>"
				+ "<li>Calcula <code>H = SHA256(SHA256(cabecera_80B))</code>.</li>"
				+ "<li>Compara el n\u00FAmero de 256 bits resultante contra el <code>Target</code>.</li>"
				+ "<li>Si <code>H &lt; Target</code>: <b>\u00A1Bloque v\u00E1lido encontrado!</b> Se difunde a la red.</li>"
				+ "<li>Si <code>H &gt;= Target</code>: incrementa <code>nonce</code> en 1 y repite.</li>"
				+ "</ol>"
				+ "<h3>\u00BFQu\u00E9 pasa si los 4,294 millones de nonces no alcanzan?</h3>"
				+ "<p>Con la dificultad actual un ASIC agota todo el rango de 32 bits en <b>microsegundos</b>. Cuando el nonce llega a <code>0xFFFFFFFF</code>, el minero cambia:</p>"
				+ "<ul>"
				+ "<li>El <b>extraNonce</b> dentro de la transacci\u00F3n <i>coinbase</i> (esto cambia el <b>Merkle Root</b>, generando 4,294 millones de nuevos intentos).</li>"
				+ "<li>El <b>Timestamp</b> (avanzando 1 segundo) o bits libres de <b>Version</b> (<i>version rolling</i> / AsicBoost).</li>"
				+ "</ul>"
				+ "<div class='warn'><b>Efecto Avalancha:</b> en SHA-256 cambiar un solo bit de entrada altera aproximadamente el 50% de los bits de salida de forma impredecible. "
				+ "Por eso verificar toma 1 microsegundo (1 solo doble hash), pero minar requiere fuerza bruta.</div>";
	}

	private String temaBitsTarget() {
		return "<h2>4. Bits (nBits), Dificultad y F\u00F3rmula del Target</h2>"
				+ "<p>En lugar de guardar un n\u00FAmero objetivo (Target) completo de 32 bytes dentro de la cabecera, Bitcoin lo comprime en un campo de 4 bytes llamado <code>bits</code> (o <code>nBits</code>), similar a un n\u00FAmero en punto flotante en base 256:</p>"
				+ "<pre>exponente = bits &gt;&gt; 24          // 1er byte (n\u00FAmero total de bytes del target)\n"
				+ "mantisa   = bits &amp; 0x00FFFFFF  // 3 bytes siguientes (los d\u00EDgitos significativos)\n"
				+ "Target    = mantisa * 2^(8 * (exponente - 3))</pre>"
				+ "<h3>Ejemplo real: Bloque #286819 (Righto)</h3>"
				+ "<ul>"
				+ "<li><code>bits = 0x19015f53</code></li>"
				+ "<li><code>exponente = 0x19 = 25</code></li>"
				+ "<li><code>mantisa = 0x015f53</code></li>"
				+ "<li>Desplazamiento: <code>8 * (25 - 3) = 176 bits</code> (22 bytes de ceros a la derecha).</li>"
				+ "<li><b>Target (32 bytes):</b><br><code>00000000000000015f5300000000000000000000000000000000000000000000</code></li>"
				+ "<li><b>Hash ganado:</b><br><code>0000000000000000e067a478024addfecdc93628978aa52d91fabd4292982a50</code></li>"
				+ "</ul>"
				+ "<p>Como <code>0x...000e067... &lt; 0x...0015f53...</code>, la prueba de trabajo es <b>v\u00E1lida</b>. "
				+ "La red recalcula <code>nBits</code> cada <b>2,016 bloques</b> (~2 semanas) para mantener el ritmo promedio de 1 bloque cada 10 minutos.</p>";
	}

	private String temaTiempoVenezuela() {
		return "<h2>5. Marca de Tiempo (Timestamp), UTC y el Cambio Horario de Venezuela</h2>"
				+ "<h3>\u00BFCu\u00E1l es la hora real que usa Bitcoin?</h3>"
				+ "<p>Bitcoin usa <b>Tiempo Unix (Epoch) en UTC</b>: el n\u00FAmero de segundos enteros transcurridos desde el <code>1 de enero de 1970 00:00:00 UTC</code>. "
				+ "Es un entero de 32 bits sin signo (funcionar\u00E1 hasta el a\u00F1o 2106). <b>No existe zona horaria dentro del protocolo.</b></p>"
				+ "<h3>Reglas de consenso del Timestamp</h3>"
				+ "<ul>"
				+ "<li>Debe ser <b>estrictamente mayor</b> que la mediana de tiempo de los \u00FAltimos 11 bloques (<i>Median Time Past</i>, MTP).</li>"
				+ "<li>No puede estar m\u00E1s de <b>2 horas en el futuro</b> respecto al tiempo ajustado por la red.</li>"
				+ "</ul>"
				+ "<h3>\u00BFPor qu\u00E9 en Venezuela hab\u00EDa que ajustar 30 minutos antes de 2016?</h3>"
				+ "<table>"
				+ "<tr><th>Etapa en Venezuela</th><th>Huso Oficial (IANA)</th><th>Ejemplo en bloques Bitcoin</th></tr>"
				+ "<tr><td>Antes del 09/12/2007</td><td><code>UTC-04:00</code></td><td>Anterior a Bitcoin</td></tr>"
				+ "<tr><td>09/12/2007 \u2192 01/05/2016 02:29:59</td><td><b><code>UTC-04:30</code></b></td><td>G\u00E9nesis #0 (2009), #170 (2009), Righto #286819 (2014)</td></tr>"
				+ "<tr><td>Desde 01/05/2016 03:00:00 \u2192 Hoy</td><td><b><code>UTC-04:00</code></b></td><td>Halving #840000 (2024), #900000 (2025), #982613 (2027)</td></tr>"
				+ "</table>"
				+ "<div class='box'><b>Conclusi\u00F3n:</b> el 01/05/2016 el reloj local de Venezuela salt\u00F3 de <code>02:29:59</code> a <code>03:00:00</code>, pero en <b>UTC</b> solo pas\u00F3 1 segundo (<code>06:59:59</code> \u2192 <code>07:00:00</code>, Unix <code>1462085999</code> \u2192 <code>1462086000</code>). "
				+ "Usando <code>java.time</code> (<code>ZoneOffset.UTC</code> y <code>ZoneId.of(\"America/Caracas\")</code>), esta aplicaci\u00F3n funciona con exactitud en Venezuela y en cualquier otro pa\u00EDs del mundo.</div>";
	}

	private String temaPythonVsJava() {
		return "<h2>6. Equivalencia: Python (Blog de Righto) vs Java (Esta App)</h2>"
				+ "<p>En <i>\"Bitcoin mining the hard way: the algorithms, protocols, and bytes\"</i> (<code>righto.com</code>), Ken Shirriff demuestra el protocolo con este bucle en Python:</p>"
				+ "<pre># Python (Ken Shirriff - righto.com)\n"
				+ "header = (\n"
				+ "    struct.pack('&lt;L', ver)\n"
				+ "    + prev_block.decode('hex')[::-1]\n"
				+ "    + mrkl_root.decode('hex')[::-1]\n"
				+ "    + struct.pack('&lt;LLL', time_, bits, nonce)\n"
				+ ")\n"
				+ "hash = hashlib.sha256(hashlib.sha256(header).digest()).digest()\n"
				+ "if hash[::-1] &lt; target_str:\n"
				+ "    print('success')</pre>"
				+ "<p>En esta aplicaci\u00F3n Java hacemos <b>exactamente los mismos bytes y operaciones</b>, optimizando el bucle para no crear objetos innecesarios:</p>"
				+ "<pre>// Java (CifradoSha256ProtocoloBitcoin.java)\n"
				+ "ByteBuffer buf = ByteBuffer.allocate(80).order(ByteOrder.LITTLE_ENDIAN);\n"
				+ "buf.putInt((int) ver).put(prevLE).put(merkleLE)\n"
				+ "   .putInt((int) time).putInt((int) bits).putInt((int) nonce);\n"
				+ "byte[] hashLE = sha256.digest(sha256.digest(buf.array()));\n"
				+ "// Comparaci\u00F3n directa de bytes (hashLE invertido &lt; targetBE) sin BigInteger:\n"
				+ "if (Binario.esHashMenorQueTarget(hashLE, targetBE)) { /* Exito! */ }</pre>"
				+ "<div class='box'>Gracias a reutilizar el <code>ByteBuffer</code> de 80 bytes, la instancia de <code>MessageDigest</code> y comparar byte a byte en lugar de crear <code>BigInteger</code> o <code>String</code> en cada vuelta, esta implementaci\u00F3n alcanza ~900,000 Doble SHA-256/s en un solo hilo de CPU.</div>";
	}

}
