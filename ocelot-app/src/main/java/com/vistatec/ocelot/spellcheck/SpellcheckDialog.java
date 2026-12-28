package com.vistatec.ocelot.spellcheck;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

import com.vistatec.ocelot.lqi.model.LQISeverity;

/**
 * Dialog providing graphical tools for checking and correcting spelling.
 */
public class SpellcheckDialog extends JDialog implements ActionListener, ListSelectionListener {

	/** The serial version UID. */
	private static final long serialVersionUID = 1L;

	/** The text fields' width, in columns. */
	private static final int TXT_COLUMNS = 25;

	/** The gap between controls, in pixels. */
	private static final int GAP = 8;

	/** How many suggestions show without scrolling. */
	private static final int VISIBLE_SUGGESTIONS = 5;

    /** The learn button. */
    private JButton btnLearn;

    /** The ignore button. */
    private JButton btnIgnore;

    /** The ignore all button. */
    private JButton btnIgnoreAll;

	/** The replace button. */
	private JButton btnReplace;

	/** The replace all button. */
	private JButton btnReplaceAll;

    /** The add LQI button. */
    private JButton btnAddLqi;

    /** The add LQI all button. */
    private JButton btnAddLqiAll;

    /** The LQI severity selector */
    private JComboBox<LQISeverity> cbxSeverity;

    /** The unknown word text field. */
    private JTextField txtUnknownWord;

    /** The replacement word text field. */
    private JTextField txtReplaceWord;

    /** The progress bar shown while loading. */
    private JProgressBar progressBar;

    /** The suggested replacements. */
    private JList<String> lstSuggestions;

    /** The label for messages to the user. */
    private JLabel lblMessage;

	/** The controller. */
	private SpellcheckController controller;

    /** The currently displayed check result */
    private CheckResult result;

	/**
     * Constructor.
     * 
     * @param owner
     *            the owner window
     * @param controller
     *            the controller
     * @param severities
     *            the severity settings for LQIs
     */
    public SpellcheckDialog(Window owner, SpellcheckController controller, List<LQISeverity> severities) {

		super(owner);
		setModal(false);
		this.controller = controller;
		makeFrame();
        setSeverities(severities);
        // Sized by its contents (the progress bar is showing now). It can be
        // made larger, not smaller (see windowOpened).
        pack();
        setLocationRelativeTo(getOwner());
	}

	/**
	 * Makes the frame.
	 */
	private void makeFrame() {

        setTitle("Spellcheck");
        JPanel content = new JPanel(new GridBagLayout());
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        setContentPane(content);

        txtUnknownWord = new JTextField(TXT_COLUMNS);
        txtUnknownWord.setEditable(false);
        btnLearn = new JButton("Learn");
        configButton(btnLearn);
        addRow(content, 0, "Unknown word:", txtUnknownWord, btnLearn);

        txtReplaceWord = new JTextField(TXT_COLUMNS);
        addRow(content, 1, "Replace with:", txtReplaceWord, null);

        lstSuggestions = new JList<>();
        lstSuggestions.addListSelectionListener(this);
        // Rows one line of text high, as wide as the suggestions.
        lstSuggestions.setPrototypeCellValue("Wg");
        lstSuggestions.setFixedCellWidth(-1);
        lstSuggestions.setVisibleRowCount(VISIBLE_SUGGESTIONS);
        {
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.gridy = 2;
            c.anchor = GridBagConstraints.FIRST_LINE_END;
            c.insets = new Insets(3, 0, GAP, GAP);
            content.add(new JLabel("Suggestions:"), c);
        }
        {
            // The list takes any extra room when the window is enlarged.
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 1;
            c.gridy = 2;
            c.fill = GridBagConstraints.BOTH;
            c.weightx = 1;
            c.weighty = 1;
            c.insets = new Insets(0, 0, GAP, 0);
            content.add(new JScrollPane(lstSuggestions), c);
        }
        {
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.gridy = 3;
            c.gridwidth = GridBagConstraints.REMAINDER;
            c.anchor = GridBagConstraints.LINE_START;
            c.insets = new Insets(GAP, 0, GAP, 0);
            content.add(getActionButtons(), c);
        }
        {
            // The progress bar and the message share the last row: the
            // message is shown once checking is over.
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.gridy = 4;
            c.gridwidth = GridBagConstraints.REMAINDER;
            c.fill = GridBagConstraints.HORIZONTAL;
            progressBar = new JProgressBar();
            progressBar.setIndeterminate(true);
            content.add(progressBar, c);
            lblMessage = new JLabel();
            lblMessage.setVisible(false);
            content.add(lblMessage, c);
        }

        setAllEnabled(false);
		setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowOpened(WindowEvent e) {
				// Only now is the window frame's size known on every platform
				// (on X11 it can grow once shown), so the packed size is right.
				setMinimumSize(getSize());
			}

			@Override
			public void windowClosing(WindowEvent e) {
				controller.closeDialog();
			}
		});
        addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowLostFocus(WindowEvent e) {
                if (!isChild(e.getOppositeWindow())) {
                    setAllEnabled(false);
                }
            }

            @Override
            public void windowGainedFocus(WindowEvent e) {
                if (result != null && !isChild(e.getOppositeWindow())) {
                    setAllEnabled(true);
                    if (controller.segmentsWereModified()) {
                        controller.checkSpelling();
                    }
                }
            }
        });
	}

    /**
     * Adds a row of a label, a text field that stretches, and an optional
     * button.
     */
    private static void addRow(JPanel panel, int row, String label, JTextField field, JButton button) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = row;
        c.anchor = GridBagConstraints.LINE_END;
        c.insets = new Insets(0, 0, GAP, GAP);
        panel.add(new JLabel(label), c);

        c = new GridBagConstraints();
        c.gridx = 1;
        c.gridy = row;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(0, 0, GAP, 0);
        panel.add(field, c);

        if (button != null) {
            c = new GridBagConstraints();
            c.gridx = 2;
            c.gridy = row;
            c.insets = new Insets(0, GAP, GAP, 0);
            panel.add(button, c);
        }
    }

    private boolean isChild(Component c) {
        if (c == null) {
            return false;
        }
        Container parent = c.getParent();
        return parent == this || isChild(parent);
    }

	/**
	 * Gets the action buttons, two rows of three at a common width, and the
	 * severity for the LQIs they add.
	 */
	private Component getActionButtons() {

        JPanel buttons = new JPanel(new GridLayout(2, 3, GAP, GAP));
        btnIgnore = new JButton("Ignore");
        btnReplace = new JButton("Replace");
        btnAddLqi = new JButton("Add LQI");
        btnIgnoreAll = new JButton("Ignore All");
        btnReplaceAll = new JButton("Replace All");
        btnAddLqiAll = new JButton("Add LQI All");
        for (JButton btn : new JButton[] { btnIgnore, btnReplace, btnAddLqi, btnIgnoreAll, btnReplaceAll,
                btnAddLqiAll }) {
            configButton(btn);
            buttons.add(btn);
        }
        cbxSeverity = new JComboBox<>();

        JPanel row = new JPanel(new GridBagLayout());
        row.add(buttons, new GridBagConstraints());
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 1;
        c.insets = new Insets(0, GAP, 0, 0);
        row.add(cbxSeverity, c);
		return row;
	}

	/**
	 * Configures a button.
	 * 
	 * @param btn
	 *            the button.
	 */
	private void configButton(JButton btn) {

		btn.addActionListener(this);
	}

	/**
	 * Makes the window larger if its contents have grown, as a long message
	 * or new severities can.
	 */
	private void growToFit() {
        if (!isDisplayable()) {
            return;
        }
        Dimension wanted = getPreferredSize();
        if (wanted.width > getWidth() || wanted.height > getHeight()) {
            setSize(Math.max(wanted.width, getWidth()), Math.max(wanted.height, getHeight()));
        }
	}

	/**
	 * Opens the dialog.
	 */
	public void open() {
		setVisible(true);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * java.awt.event.ActionListener#actionPerformed(java.awt.event.ActionEvent)
	 */
	@Override
	public void actionPerformed(ActionEvent e) {

        if (e.getSource().equals(btnLearn)) {
            learn();
        } else if (e.getSource().equals(btnIgnore)) {
            controller.ignoreOne();
        } else if (e.getSource().equals(btnIgnoreAll)) {
            controller.ignoreAll();
		} else if (e.getSource().equals(btnReplace)) {
			replace();
		} else if (e.getSource().equals(btnReplaceAll)) {
			replaceAll();
        } else if (e.getSource().equals(btnAddLqi)) {
            addLqi();
        } else if (e.getSource().equals(btnAddLqiAll)) {
            addLqiAll();
		}
	}

    private void addLqi() {
        controller.addLqi((LQISeverity) cbxSeverity.getSelectedItem());
    }

    private void addLqiAll() {
        controller.addLqiAll((LQISeverity) cbxSeverity.getSelectedItem());
    }

    private void learn() {
        controller.learnWord(txtUnknownWord.getText());
    }

	/**
	 * Replaces all instances.
	 */
	private void replaceAll() {
        controller.replaceAll(txtReplaceWord.getText());
	}

	/**
	 * Replaces the last found string with the text contained in the replace
	 * text field.
	 */
	private void replace() {
        controller.replace(txtReplaceWord.getText());
	}

	/**
	 * Closes the dialog.
	 */
	private void close() {

		controller.closeDialog();
		setVisible(false);
	}

    public void setProgress(int cur, int max) {
        progressBar.setIndeterminate(false);
        progressBar.setValue(cur);
        progressBar.setMaximum(max);
    }

    private void setAllEnabled(boolean enabled) {
        setAllEnabledImpl(this, enabled);
        lblMessage.setEnabled(true);
    }

    private static void setAllEnabledImpl(Container container, boolean enabled) {
        for (Component c : container.getComponents()) {
            c.setEnabled(enabled);
            if (c instanceof Container) {
                setAllEnabledImpl((Container) c, enabled);
            }
        }
    }

    public void setResult(CheckResult result) {
        this.result = result;
        setProgressVisible(false);
        txtReplaceWord.setText(null);
        if (result != null) {
            setAllEnabled(true);
            txtUnknownWord.setText(result.getWord());
            List<String> suggestions = result.getSuggestions();
            lstSuggestions.setListData(suggestions.toArray(new String[suggestions.size()]));
        } else {
            setAllEnabled(false);
            txtUnknownWord.setText(null);
            lstSuggestions.setListData(new String[0]);
            setTitle("Spellcheck");
        }
    }

    public void setRemaining(int remaining) {
        setTitle("Spellcheck (" + remaining + " remaining)");
    }

    @Override
    public void valueChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) {
            return;
        }
        if (e.getSource() == lstSuggestions) {
            txtReplaceWord.setText(lstSuggestions.getSelectedValue());
        }
    }

    public void setMessage(String msg) {
        lblMessage.setText(msg);
        lblMessage.setVisible(msg != null);
        growToFit();
    }

    public void setProgressVisible(boolean visible) {
        progressBar.setVisible(visible);
    }

    public final void setSeverities(List<LQISeverity> severities) {
        cbxSeverity.setModel(new DefaultComboBoxModel<>(severities.toArray(new LQISeverity[severities.size()])));
        growToFit();
    }

}
