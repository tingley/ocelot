package com.vistatec.ocelot.extensions;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;

import com.vistatec.ocelot.plugin.api.PluginException;

/**
 * Extensions &gt; Plugin Settings: one tab per plugin settings page. OK applies
 * every page in order; a page that throws a {@link PluginException} is shown
 * with its message and the dialog stays open.
 */
public class PluginSettingsDialog extends JDialog {
	private static final long serialVersionUID = 1L;

	private final ExtensionHost host;
	private final List<ExtensionHost.Page> pages;
	private final JTabbedPane tabs = new JTabbedPane();

	private PluginSettingsDialog(Window owner, ExtensionHost host) {
		super(owner, "Plugin Settings", ModalityType.APPLICATION_MODAL);
		this.host = host;
		this.pages = host.createSettingsPages();
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);

		JPanel content = new JPanel(new BorderLayout(0, 10));
		content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		if (pages.isEmpty()) {
			content.add(new JLabel("None of the installed plugins has settings.", SwingConstants.CENTER),
					BorderLayout.CENTER);
		} else {
			for (ExtensionHost.Page p : pages) {
				JComponent c;
				try {
					c = p.page.component();
				} catch (RuntimeException | LinkageError e) {
					host.report(p.pluginName, e);
					c = new JLabel("This page could not be shown.");
				}
				JPanel north = new JPanel(new BorderLayout());
				north.add(c, BorderLayout.NORTH);
				north.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
				tabs.addTab(p.pluginName, north);
			}
			content.add(tabs, BorderLayout.CENTER);
		}

		JButton ok = new JButton("OK");
		JButton cancel = new JButton("Cancel");
		ok.addActionListener(e -> ok());
		cancel.addActionListener(e -> cancel());
		ok.setEnabled(!pages.isEmpty());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.add(ok);
		buttons.add(cancel);
		content.add(buttons, BorderLayout.SOUTH);
		setContentPane(content);
		getRootPane().setDefaultButton(ok);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				cancelPages();
			}
		});
		pack();
		setLocationRelativeTo(owner);
	}

	/** Shows the dialog and waits until it is closed. Call on the event thread. */
	public static void show(Window owner, ExtensionHost host) {
		new PluginSettingsDialog(owner, host).setVisible(true);
	}

	private void ok() {
		for (int i = 0; i < pages.size(); i++) {
			ExtensionHost.Page p = pages.get(i);
			try {
				p.page.apply();
			} catch (PluginException e) {
				tabs.setSelectedIndex(i);
				JOptionPane.showMessageDialog(this, e.getMessage(), p.pluginName,
						e.getSeverity() == PluginException.Severity.WARNING ? JOptionPane.WARNING_MESSAGE
								: JOptionPane.ERROR_MESSAGE);
				return;
			} catch (RuntimeException | LinkageError e) {
				tabs.setSelectedIndex(i);
				host.report(p.pluginName, e);
				return;
			}
		}
		dispose();
	}

	private void cancel() {
		cancelPages();
		dispose();
	}

	private void cancelPages() {
		for (ExtensionHost.Page p : pages) {
			try {
				p.page.cancel();
			} catch (RuntimeException | LinkageError e) {
				// Nothing to do for the user; the page is going away.
				org.slf4j.LoggerFactory.getLogger(PluginSettingsDialog.class)
						.warn("Settings page of " + p.pluginName + " failed on cancel", e);
			}
		}
	}
}
