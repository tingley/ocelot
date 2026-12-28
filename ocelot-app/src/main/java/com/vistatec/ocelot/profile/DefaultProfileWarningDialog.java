package com.vistatec.ocelot.profile;

import java.awt.BorderLayout;
import java.awt.Component;

import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

public class DefaultProfileWarningDialog {

	private Component owner;

	private JCheckBox ckNotShowAgain;

	public DefaultProfileWarningDialog(Component owner) {

		this.owner = owner;
	}

	public void promptWarningMessage() {

		JOptionPane.showMessageDialog(owner, getMainComponent(),
		        "Ocelot Default Configuration", JOptionPane.WARNING_MESSAGE);
	}

	private Component getMainComponent() {
		// A label, not an editable text area. It wraps at a width set by the
		// font size, and the dialog takes whatever height that needs.
		JLabel message = new JLabel();
		int wrapWidth = 25 * message.getFont().getSize();
		message.setText("<html><body style='width: " + wrapWidth + "px'>"
		        + "<p>The default configuration has been loaded.</p>"
		        + "<p>You can customize your own configuration by setting up a profile in the "
		        + "Workspace window (File&nbsp;&gt;&nbsp;Workspace).</p></body></html>");

		ckNotShowAgain = new JCheckBox("Do not show again");
		ckNotShowAgain.setFont(message.getFont());

		JPanel panel = new JPanel(new BorderLayout(0, 12));
		panel.add(message, BorderLayout.CENTER);
		panel.add(ckNotShowAgain, BorderLayout.PAGE_END);
		return panel;
	}
	
	public boolean isDoNotShowAgainFlagged(){
		return ckNotShowAgain.isSelected();
	}

}
