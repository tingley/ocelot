package com.vistatec.ocelot.tm.gui.configuration;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextField;
import javax.swing.border.LineBorder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.ui.IntegerDocument;
import com.vistatec.ocelot.ui.WindowSizing;

/**
 * Modal dialog letting users save fuzzy threshold and max results settings. 
 */
public class TmSettingsDialog extends JDialog implements Runnable,
        ActionListener {

    private static final Logger LOG = LoggerFactory.getLogger(TmSettingsDialog.class);

    /**serial version UID.  */ 
    private static final long serialVersionUID = -6912724603474734606L;

    /** Text fields width, in columns. */
    private static final int TXT_COLUMNS = 4;

    /** The controller. */
    private TmGuiConfigController controller;

    /** The fuzzy threshold text field. */
    private JTextField txtFuzzyThreshold;

    /** The max results text field. */
    private JTextField txtMaxResultNum;

    /** The OK button. */
    private JButton btnOk;

    /** The Cancel button. */
    private JButton btnCancel;

    /** The old threshold value. */
    private String oldThreshold;

    /** The old max results value. */
    private String oldMaxResults;

    /** 
     * Constructor.
     * @param owner the owner dialog.
     * @param controller the controller.
     */
    public TmSettingsDialog(final JDialog owner,
            final TmGuiConfigController controller) {

        super(owner, true);
        this.controller = controller;

    }

    /**
     * Constructor.
     * @param owner the owner frame.
     * @param controller the controller. 
     */
    public TmSettingsDialog(final JFrame owner,
            final TmGuiConfigController controller) {

        super(owner, true);
        this.controller = controller;

    }

    /**
     * Builds the main panel, displaying text fields and labels. 
     * @return the main panel.
     */
    private Component getMainPanel() {

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(15, 12, 7, 12));
        txtMaxResultNum = new JTextField(TXT_COLUMNS);
        configTextField(txtMaxResultNum);
        addRow(panel, 0, "Max. Results Number", txtMaxResultNum, null);
        txtFuzzyThreshold = new JTextField(TXT_COLUMNS);
        configTextField(txtFuzzyThreshold);
        addRow(panel, 1, "Fuzzy Threshold", txtFuzzyThreshold, "%");
        return panel;
    }

    /**
     * Adds a row of a right-aligned label, a text field and an optional unit.
     */
    private static void addRow(JPanel panel, int row, String label, JTextField field, String unit) {

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = row;
        c.anchor = GridBagConstraints.LINE_END;
        c.insets = new Insets(0, 0, 8, 8);
        panel.add(new JLabel(label), c);
        c = new GridBagConstraints();
        c.gridx = 1;
        c.gridy = row;
        c.anchor = GridBagConstraints.LINE_START;
        c.insets = new Insets(0, 0, 8, 0);
        panel.add(field, c);
        if (unit != null) {
            c = new GridBagConstraints();
            c.gridx = 2;
            c.gridy = row;
            c.anchor = GridBagConstraints.LINE_START;
            c.insets = new Insets(0, 5, 8, 0);
            panel.add(new JLabel(unit), c);
        }
    }

    /**
     * Builds the bottom panel displaying Ok and Cancel buttons.
     * @return the bottom panel.
     */
    private Component getBottomPanel() {

        JPanel buttonPanel = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 10, 10));
        btnOk = new JButton("Ok");
        btnOk.addActionListener(this);
        btnCancel = new JButton("Cancel");
        btnCancel.addActionListener(this);
        buttonPanel.add(btnOk);
        buttonPanel.add(btnCancel);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.add(new JSeparator(JSeparator.HORIZONTAL), BorderLayout.NORTH);
        bottomPanel.add(buttonPanel, BorderLayout.CENTER);

        return bottomPanel;

    }

    /**
     * Configures the text field.
     * @param text the text field.
     */
    private void configTextField(final JTextField text) {
        text.setDocument(new IntegerDocument());
        text.setHorizontalAlignment(JTextField.RIGHT);
    }

    /*
     * (non-Javadoc)
     * @see java.lang.Runnable#run()
     */
    @Override
    public void run() {

        setTitle("TM Settings");
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        add(getMainPanel(), BorderLayout.CENTER);
        add(getBottomPanel(), BorderLayout.SOUTH);
        load();
        WindowSizing.sizeToContents(this);
        setLocationRelativeTo(getOwner());
        setVisible(true);

    }

    /**
     * Loads dialog fields.
     */
    private void load() {

        oldThreshold = String.valueOf(controller.getFuzzyThreshold());
        oldMaxResults = String.valueOf(controller.getMaxResults());
        txtFuzzyThreshold.setText(oldThreshold);
        txtMaxResultNum.setText(oldMaxResults);
    }

    /**
     * Saves the inserted values.
     */
    private void save() {
        String thresholdString = txtFuzzyThreshold.getText();
        String maxResultsString = txtMaxResultNum.getText();
        boolean showMessage = false;
        boolean canSave = true;
        if (thresholdString.isEmpty()) {
            txtFuzzyThreshold.setBorder(new LineBorder(Color.red));
            showMessage = true;
        }
        if (maxResultsString.isEmpty()) {
            txtMaxResultNum.setBorder(new LineBorder(Color.red));
            showMessage = true;
        }
        if (showMessage) {
            int option = JOptionPane
                    .showConfirmDialog(
                            this,
                            "Empty fields are not admitted. Do you want to use default values?",
                            "TM Settings Empty Fields",
                            JOptionPane.YES_NO_OPTION);
            if (option == JOptionPane.YES_OPTION) {
                if (thresholdString.isEmpty()) {
                    thresholdString = String.valueOf(controller
                            .getDefaultFuzzyThreshold());
                }
                if (maxResultsString.isEmpty()) {
                    maxResultsString = String.valueOf(controller
                            .getDefaultMaxResults());
                }
                
            } else {
                canSave = false;
            }
        }
        if (canSave) {
            if (!oldThreshold.equals(thresholdString)
                    || !oldMaxResults.equals(maxResultsString)) {

                float threshold = Float.parseFloat(thresholdString) / 100;
                int maxResults = Integer.parseInt(maxResultsString);
                try {
                    controller.saveTmSettings(threshold, maxResults);
                    close();
                } catch (TransferException e) {
                    LOG.trace("Error while saving TM settings: threshold = "
                                    + threshold + " - max results = "
                                    + maxResults, e);
                    JOptionPane.showMessageDialog(this,
                            "An error has occurred while saving settings.",
                            "TM Settings Error", JOptionPane.ERROR_MESSAGE);
                }
            } else {
                close();
            }
        }
    }

    /**
     * Discards changes.
     */
    private void cancel() {

        close();
    }

    /**
     * Closes the dialog.
     */
    private void close() {

        controller.closeDialog();
        setVisible(false);
        dispose();
    }

    /*
     * (non-Javadoc)
     * @see java.awt.event.ActionListener#actionPerformed(java.awt.event.ActionEvent)
     */
    @Override
    public void actionPerformed(ActionEvent e) {

        if (e.getSource().equals(btnCancel)) {
            cancel();
        } else {
            save();
        }
    }

}
