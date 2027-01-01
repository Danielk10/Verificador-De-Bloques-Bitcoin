package com.diamon.bitcoin;

import com.diamon.ui.VentanaMinador;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class Verificador {

	public static void main(String[] args) {
		if (args.length > 0) {
			String arg = args[0];
			if ("--validar".equals(arg) || "-v".equals(arg)) {
				ValidacionBloques.main(args);
				return;
			}
			if ("--bench".equals(arg) || arg.startsWith("--mine-")) {
				try {
					MinadorHibrido.main(args);
				} catch (Throwable t) {
					t.printStackTrace();
					System.exit(1);
				}
				return;
			}
		}

		try {
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		} catch (Exception ignored) {
		}

		SwingUtilities.invokeLater(VentanaMinador::new);
	}

}
