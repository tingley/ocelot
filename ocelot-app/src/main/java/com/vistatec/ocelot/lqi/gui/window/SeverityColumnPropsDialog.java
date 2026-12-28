package com.vistatec.ocelot.lqi.gui.window;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.LineBorder;

import com.vistatec.ocelot.lqi.gui.FloatDocument;
import com.vistatec.ocelot.lqi.model.LQISeverity;
import com.vistatec.ocelot.ui.WindowSizing;

/**
 * The severity column properties dialog.
 */
public class SeverityColumnPropsDialog extends JDialog implements
        ActionListener {

	/** The serial version UID. */
	private static final long serialVersionUID = -464954861504652213L;

	/** The text fields' width, in columns. */
	private static final int TXT_COLUMNS = 12;

	/** The LQI grid dialog. */
	private LQIConfigurationEditDialog lqiGridDialog;

	/** The severity. */
	private LQISeverity severity;

	/** The severity score text field. */
	private JTextField txtSeverityScore;

	/** The severity name text field. */
	private JTextField txtSeverityName;

	/** The ok button. */
	private JButton btnOk;

	/** The cancel button. */
	private JButton btnCancel;

	/**
	 * Constructor.
	 * @param ownerDialog the owner dialog
	 * @param location the location
	 * @param severity the severity
	 */
	public SeverityColumnPropsDialog(LQIConfigurationEditDialog ownerDialog, Point location,
	        LQISeverity severity) {

		super(ownerDialog, true);
		this.lqiGridDialog = ownerDialog;
		this.severity = severity;
		makeDialog(location);
	}

	/**
	 * Makes the dialog.
	 * @param location the location where the dialog has to be displayed.
	 */
	private void makeDialog(Point location) {

		setTitle("Severity Column Properties");

		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBorder(BorderFactory.createEmptyBorder(15, 12, 5, 12));

		txtSeverityName = new JTextField(TXT_COLUMNS);
		if (severity != null) {
			txtSeverityName.setText(severity.getName());
		}
		addRow(panel, 0, "Severity Name", txtSeverityName);
		txtSeverityScore = new JTextField(TXT_COLUMNS);
		txtSeverityScore.setDocument(new FloatDocument());
		if (severity != null) {
			txtSeverityScore.setText(String.valueOf(severity.getScore()));
		}
		addRow(panel, 1, "Severity Score", txtSeverityScore);
		add(panel, BorderLayout.CENTER);

		JPanel bottomPanel = new JPanel();
		bottomPanel.setLayout(new FlowLayout(FlowLayout.RIGHT, 10, 10));
		btnCancel = new JButton("Cancel");
		btnOk = new JButton("Ok");
		btnCancel.addActionListener(this);
		btnOk.addActionListener(this);
		bottomPanel.add(btnOk);
		bottomPanel.add(btnCancel);
		add(bottomPanel, BorderLayout.SOUTH);
		WindowSizing.sizeToContents(this);
		if (location != null) {
			setLocation(location);
		} else {
			setLocationRelativeTo(getOwner());
		}
	}

	/**
	 * Adds a row of a right-aligned label and a text field that stretches.
	 */
	private static void addRow(JPanel panel, int row, String label, JTextField field) {

		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = row;
		c.anchor = GridBagConstraints.LINE_END;
		c.insets = new Insets(0, 0, 8, 8);
		panel.add(new JLabel(label), c);
		c = new GridBagConstraints();
		c.gridx = 1;
		c.gridy = row;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1;
		c.insets = new Insets(0, 0, 8, 0);
		panel.add(field, c);
	}

	/**
	 * Saves the severity column properties.
	 */
	public void save() {

		boolean validFields = true;
		if (txtSeverityName.getText().isEmpty()) {
			txtSeverityName.setBorder(new LineBorder(Color.red));
			validFields = false;
		} else {
			txtSeverityName.setBorder(new JTextField().getBorder());
		}
		if (txtSeverityScore.getText().isEmpty()) {
			txtSeverityScore.setBorder(new LineBorder(Color.red));
			validFields = false;
		} else {
			txtSeverityScore.setBorder(new JTextField().getBorder());
		}
		if (validFields) {
			String newName = txtSeverityName.getText();
			if (lqiGridDialog.checkSeverityName(severity, newName)) {
				
				if (severity == null) {
					severity = new LQISeverity();
					severity.setName(newName);
					severity.setScore(Double.parseDouble(txtSeverityScore
					        .getText()));
					lqiGridDialog.createSeverityColumn(severity);
				} else {
					LQISeverity newSeverity = new LQISeverity(
							newName,
					        Double.parseDouble(txtSeverityScore.getText()));
					lqiGridDialog.severityChanged(severity, newSeverity);
				}
				close();
			} else {
				JOptionPane
		        .showMessageDialog(
		                this,
		                "A severity named \""
		                        + newName
		                        + "\" already exists.\nPlease, choose a different name.",
		                "Severity Duplicate",
		                JOptionPane.WARNING_MESSAGE);
			}

		} else {
			JOptionPane.showMessageDialog(this, "Please, fill all fields.",
			        "Mandatory fields", JOptionPane.WARNING_MESSAGE);
		}

	}

	/**
	 * Closes the dialog.
	 */
	public void close() {

		setVisible(false);
		dispose();
	}

	/**
	 * Gets the score value.
	 * @return the score value.
	 */
	public String getInsertedScoreValue() {
		return txtSeverityScore.getText();
	}

	/*
	 * (non-Javadoc)
	 * @see java.awt.event.ActionListener#actionPerformed(java.awt.event.ActionEvent)
	 */
	@Override
	public void actionPerformed(ActionEvent e) {

		if (e.getSource().equals(btnCancel)) {
			close();
		} else if (e.getSource().equals(btnOk)) {
			save();
		}
	}

}
