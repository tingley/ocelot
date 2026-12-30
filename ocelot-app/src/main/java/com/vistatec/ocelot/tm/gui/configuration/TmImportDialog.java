package com.vistatec.ocelot.tm.gui.configuration;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.NumberFormat;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;

import com.vistatec.ocelot.tm.TmImportProgress;
import com.vistatec.ocelot.ui.WindowSizing;

/**
 * Shows how indexing a TM is going, and (if it can be) lets the user stop it.
 * Modal, so nothing else changes the TMs meanwhile; the import itself runs
 * on another thread, and calls this as its {@link TmImportProgress}.
 */
class TmImportDialog extends JDialog implements TmImportProgress {

	private static final long serialVersionUID = 1L;

	private final JLabel count = new JLabel(" ");
	private final JButton btnCancel = new JButton("Cancel");
	private volatile boolean cancelled;

	TmImportDialog(Window owner, String title, String message, boolean cancellable) {
		super(owner, title, ModalityType.APPLICATION_MODAL);
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				if (cancellable) {
					cancel();
				}
			}
		});

		JProgressBar bar = new JProgressBar();
		bar.setIndeterminate(true); // a TMX doesn't say how many units it has
		Dimension size = bar.getPreferredSize();
		bar.setPreferredSize(new Dimension(Math.max(size.width, 360), size.height));

		JPanel center = new JPanel(new GridLayout(0, 1, 0, 6));
		center.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
		center.add(new JLabel(message));
		center.add(bar);
		center.add(count);
		add(center, BorderLayout.CENTER);

		btnCancel.addActionListener(e -> cancel());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
		buttons.add(btnCancel);
		if (cancellable) {
			add(buttons, BorderLayout.SOUTH);
		} else {
			center.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
		}

		WindowSizing.sizeToContents(this);
		setLocationRelativeTo(owner);
	}

	private void cancel() {
		cancelled = true;
		btnCancel.setEnabled(false);
		count.setText("Cancelling...");
	}

	@Override
	public void unitsIndexed(int units) {
		String text = NumberFormat.getIntegerInstance().format(units) + " translation units indexed";
		SwingUtilities.invokeLater(() -> {
			if (!cancelled) {
				count.setText(text);
			}
		});
	}

	@Override
	public boolean isCancelled() {
		return cancelled;
	}
}
