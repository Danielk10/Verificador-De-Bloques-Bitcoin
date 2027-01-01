package com.diamon.bitcoin;

import com.diamon.ui.VentanaMinador;

import javax.swing.SwingUtilities;

public class Verificador {

	public static void main(String[] args) {
		if (args.length > 0 && ("--validar".equals(args[0]) || "-v".equals(args[0]))) {
			ValidacionBloques.main(args);
			return;
		}

		SwingUtilities.invokeLater(VentanaMinador::new);
	}

}
