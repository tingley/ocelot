package com.vistatec.ocelot.findrep;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;

/**
 * Dialog providing graphical tools for performing the find and replace
 * functionality.
 */
public class FindReplaceDialog extends JDialog implements ActionListener,
		ItemListener {

	/** The serial version UID. */
	private static final long serialVersionUID = 1L;

	/** The text fields' width, in columns. */
	private static final int TXT_COLUMNS = 30;

	/** The space between components. */
	private static final int GAP = 8;

	/** The text displaying the number of found occurrences. */
	private static final String OCCUR_NUM_LBL_TEXT = "Found $$$ occurrences. ";

	/** The string to be replaced with the actual number of occurrences. */
	private static final String OCCUR_NUM_REPLACE_STRING = "$$$";

	/** The find next button. */
	private JButton btnFindNext;

	/** The replace button. */
	private JButton btnReplace;

	/** The replace all button. */
	private JButton btnReplaceAll;

	/** The find all button. */
	private JButton btnFindAll;

	/** The close button. */
	private JButton btnClose;

	/** The find text field. */
	private JTextField txtFind;

	/** The replace text field. */
	private JTextField txtReplace;

	/** The case sensitive check box. */
	private JCheckBox ckCaseSensitive;

	/** The whole word check box. */
	private JCheckBox ckWholeWord;

	/** The wrap search check box. */
	private JCheckBox ckWrapSearch;

	/** The source radio button. */
	private JRadioButton rbtnSource;

	/** The target radio button. */
	private JRadioButton rbtnTarget;

	/** The up radio button. */
	private JRadioButton rbtnUp;

	/** The down radio button. */
	private JRadioButton rbtnDown;

	/** The string not found label. */
	private JLabel lblStrNotFound;

	/** The end of document reached label. */
	private JLabel lblEndOfDoc;

	/** The beginning of document reached label. */
	private JLabel lblBeginOfDoc;

	/** The label displaying the number of found occurrences. */
	private JLabel lblOccNum;

	/** The replace label. */
	private JLabel lblReplace;

	/** The controller. */
	private FindAndReplaceController controller;

	/**
	 * Constructor.
	 * 
	 * @param owner
	 *            the owner window
	 * @param controller
	 *            the controller
	 */
	public FindReplaceDialog(Window owner, FindAndReplaceController controller) {

		super(owner);
		setModal(false);
		this.controller = controller;
		makeFrame();
	}

	/**
	 * Makes the frame.
	 */
	private void makeFrame() {

		setTitle("Find/Replace");
		JPanel content = new JPanel(new GridBagLayout());
		content.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
		setContentPane(content);

		JLabel lblFind = new JLabel("Find:");
		lblReplace = new JLabel("Replace with:");
		txtFind = new JTextField(TXT_COLUMNS);
		txtReplace = new JTextField(TXT_COLUMNS);
		lblFind.setLabelFor(txtFind);
		lblReplace.setLabelFor(txtReplace);

		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(GAP / 2, 0, GAP / 2, GAP);
		c.anchor = GridBagConstraints.LINE_END;
		c.gridx = 0;
		c.gridy = 0;
		content.add(lblFind, c);
		c.gridy = 1;
		content.add(lblReplace, c);

		c.gridx = 1;
		c.gridy = 0;
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(GAP / 2, 0, GAP / 2, 0);
		content.add(txtFind, c);
		c.gridy = 1;
		content.add(txtReplace, c);

		c.gridx = 0;
		c.gridwidth = 2;
		c.gridy = 2;
		c.insets = new Insets(GAP, 0, GAP, 0);
		content.add(getSettingsPanel(), c);

		c.gridy = 3;
		c.insets = new Insets(0, 0, GAP, 0);
		content.add(getActionButtons(), c);
		// Enter in either text field finds the next occurrence.
		getRootPane().setDefaultButton(btnFindNext);

		c.gridy = 4;
		c.insets = new Insets(0, 0, 0, 0);
		content.add(getStatusRow(), c);

		// Sized from its contents (fonts and window frames vary by platform),
		// with room for the most status messages shown at once: the count of
		// occurrences and the start/end of document one. It can be made larger,
		// not smaller (see windowOpened).
		lblOccNum.setText(OCCUR_NUM_LBL_TEXT.replace(OCCUR_NUM_REPLACE_STRING, "99999"));
		lblBeginOfDoc.setVisible(true);
		pack();
		lblOccNum.setText("");
		lblBeginOfDoc.setVisible(false);
		setLocationRelativeTo(getOwner());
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
		rbtnSource.setSelected(true);

	}

	/**
	 * Gets the Find Next, Replace and Replace All buttons, all as wide as the
	 * widest.
	 */
	private Component getActionButtons() {

		btnFindNext = new JButton("Find Next");
		btnFindNext.addActionListener(this);
		btnReplace = new JButton("Replace");
		btnReplace.addActionListener(this);
		btnReplaceAll = new JButton("Replace All");
		btnReplaceAll.addActionListener(this);
		btnFindAll = new JButton("Find All");
		btnFindAll.addActionListener(this);

		JPanel buttons = new JPanel(new GridLayout(1, 3, GAP, 0));
		buttons.add(btnFindNext);
		buttons.add(btnReplace);
		buttons.add(btnReplaceAll);
		JPanel row = new JPanel(new BorderLayout());
		row.add(buttons, BorderLayout.LINE_START);
		return row;
	}

	/**
	 * Gets the bottom row: the search status messages, one per line, and the
	 * Close button.
	 */
	private Component getStatusRow() {

		btnClose = new JButton("Close");
		btnClose.addActionListener(this);
		lblStrNotFound = new JLabel("String not found.");
		lblStrNotFound.setForeground(Color.red);
		Color darkgreen = new Color(0, 153, 0);
		lblEndOfDoc = new JLabel("End of document reached.");
		lblEndOfDoc.setForeground(darkgreen);
		lblBeginOfDoc = new JLabel("Beginning of document reached.");
		lblBeginOfDoc.setForeground(darkgreen);
		lblOccNum = new JLabel();
		lblOccNum.setForeground(darkgreen);
		lblStrNotFound.setVisible(false);
		lblEndOfDoc.setVisible(false);
		lblBeginOfDoc.setVisible(false);

		JPanel messages = new JPanel();
		messages.setLayout(new BoxLayout(messages, BoxLayout.PAGE_AXIS));
		messages.add(lblStrNotFound);
		messages.add(lblOccNum);
		messages.add(lblBeginOfDoc);
		messages.add(lblEndOfDoc);

		JPanel row = new JPanel(new BorderLayout(GAP, 0));
		row.add(messages, BorderLayout.CENTER);
		row.add(btnClose, BorderLayout.LINE_END);
		return row;
	}

	/**
	 * Gets the settings panel: the Options, Direction and Scope boxes, side by
	 * side and equally wide.
	 *
	 * @return the settings panel.
	 */
	private Component getSettingsPanel() {

		JPanel settingsPanel = new JPanel(new GridLayout(1, 3, GAP, 0));
		settingsPanel.add(getOptionsPanel());
		settingsPanel.add(getDirectionPanel());
		settingsPanel.add(getScopePanel());
		return settingsPanel;
	}

	/**
	 * Gets the options panel.
	 * 
	 * @return the options panel.
	 */
	private Component getOptionsPanel() {

		JPanel optionsPanel = new JPanel();
		optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
		optionsPanel.setBorder(BorderFactory.createTitledBorder("Options"));
		ckCaseSensitive = new JCheckBox("Match Case");
		ckCaseSensitive.addItemListener(this);
		ckWholeWord = new JCheckBox("Whole Word");
		ckWholeWord.addItemListener(this);
		ckWrapSearch = new JCheckBox("Wrap Search");
		ckWrapSearch.addItemListener(this);
		optionsPanel.add(ckCaseSensitive);
		optionsPanel.add(ckWholeWord);
		optionsPanel.add(ckWrapSearch);
		return optionsPanel;
	}

	/**
	 * Gets the direction panel.
	 * 
	 * @return the direction panel.
	 */
	private Component getDirectionPanel() {

		JPanel directionPanel = new JPanel();
		directionPanel
				.setLayout(new BoxLayout(directionPanel, BoxLayout.Y_AXIS));
		directionPanel.setBorder(BorderFactory.createTitledBorder("Direction"));
		rbtnDown = new JRadioButton("Down");
		rbtnDown.addItemListener(this);
		rbtnUp = new JRadioButton("Up");
		rbtnUp.addItemListener(this);
		rbtnDown.setSelected(true);
		ButtonGroup group = new ButtonGroup();
		group.add(rbtnDown);
		group.add(rbtnUp);
		directionPanel.add(rbtnDown);
		directionPanel.add(rbtnUp);
		return directionPanel;
	}

	/**
	 * Gets the scope panel.
	 * 
	 * @return the scope panel.
	 */
	private Component getScopePanel() {
		JPanel scopePanel = new JPanel();
		scopePanel.setLayout(new BoxLayout(scopePanel, BoxLayout.Y_AXIS));
		scopePanel.setBorder(BorderFactory.createTitledBorder("Scope"));
		rbtnSource = new JRadioButton("Source");
		rbtnSource.addItemListener(this);
		rbtnTarget = new JRadioButton("Target");
		rbtnTarget.addItemListener(this);
		ButtonGroup group = new ButtonGroup();
		group.add(rbtnSource);
		group.add(rbtnTarget);
		scopePanel.add(rbtnSource);
		scopePanel.add(rbtnTarget);
		return scopePanel;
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

		if (e.getSource().equals(btnClose)) {
			close();
		} else if (e.getSource().equals(btnFindNext)) {
			findNext();
		} else if (e.getSource().equals(btnReplace)) {
			replace();
		} else if (e.getSource().equals(btnReplaceAll)) {
			replaceAll();
			// } else if (e.getSource().equals(btnFindAll)) {
			// findAll();
		}
	}

	/**
	 * Sets the search result and the proper label is displayed.
	 * 
	 * @param result
	 *            the result.
	 */
	public void setResult(int result) {

		if (result == FindAndReplaceController.RESULT_FOUND) {
			lblBeginOfDoc.setVisible(false);
			lblEndOfDoc.setVisible(false);
			lblStrNotFound.setVisible(false);
		} else if (result == FindAndReplaceController.RESULT_NOT_FOUND) {
			lblBeginOfDoc.setVisible(false);
			lblEndOfDoc.setVisible(false);
			lblStrNotFound.setVisible(true);
			lblOccNum.setVisible(false);
		} else if (result == FindAndReplaceController.RESULT_END_OF_DOC_REACHED) {
			if (rbtnDown.isSelected()) {
				lblBeginOfDoc.setVisible(false);
				lblEndOfDoc.setVisible(true);
			} else {
				lblBeginOfDoc.setVisible(true);
				lblEndOfDoc.setVisible(false);
			}
			lblStrNotFound.setVisible(false);
		}
	}

	/**
	 * Displays the number of found occurrences.
	 * 
	 * @param occurNum
	 *            the number of occurrences.
	 */
	public void displayOccurrenceNum(int occurNum) {

		lblOccNum.setText(OCCUR_NUM_LBL_TEXT.replace(OCCUR_NUM_REPLACE_STRING,
				String.valueOf(occurNum)));
		setResult(FindAndReplaceController.RESULT_FOUND);
		lblOccNum.setVisible(true);
	}

	/**
	 * Hides the number of occurrences.
	 */
	public void hideOccNumber() {

		lblOccNum.setVisible(false);
		lblBeginOfDoc.setVisible(false);
		lblEndOfDoc.setVisible(false);
	}

	/**
	 * Replaces all instances.
	 */
	private void replaceAll() {

		controller.replaceAll(txtReplace.getText());
	}

	/**
	 * Replaces the last found string with the text contained in the replace
	 * text field.
	 */
	private void replace() {

		controller.replace(txtReplace.getText());
	}

	/**
	 * Finds the next occurrence of the text contained in the find text field.
	 */
	private void findNext() {
		if (!txtFind.getText().isEmpty()) {
			controller.findNext(txtFind.getText());
		}
	}

	/**
	 * Closes the dialog.
	 */
	private void close() {

		controller.closeDialog();
		setVisible(false);
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * java.awt.event.ItemListener#itemStateChanged(java.awt.event.ItemEvent)
	 */
	@Override
	public void itemStateChanged(ItemEvent e) {

		if (e.getStateChange() == ItemEvent.SELECTED) {
			if (e.getSource().equals(rbtnSource)) {
				enableReplaceFunctionality(false);
				controller.setSourceScope();
			} else if (e.getSource().equals(rbtnTarget)) {
				enableReplaceFunctionality(true);
				controller.setTargetScope();
			} else if (e.getSource().equals(rbtnDown)) {
				controller.setSearchDirectionDown();
			} else if (e.getSource().equals(rbtnUp)) {
				controller.setSearchDirectionUp();
			}
		}
		if (e.getSource().equals(ckCaseSensitive)) {
			controller.setCaseSensitive(ckCaseSensitive.isSelected());
		} else if (e.getSource().equals(ckWholeWord)) {
			controller.setWholeWord(ckWholeWord.isSelected());
		} else if (e.getSource().equals(ckWrapSearch)) {
			controller.setWrapSearch(ckWrapSearch.isSelected());
		}
	}

	/**
	 * Enables the replace functionality.
	 * 
	 * @param enable
	 *            boolean stating if the replace functionality is enabled.
	 */
	private void enableReplaceFunctionality(boolean enable) {

		txtReplace.setEnabled(enable);
		btnReplace.setEnabled(enable);
		btnReplaceAll.setEnabled(enable);
		lblReplace.setEnabled(enable);
	}

	/**
	 * Gets the selected scope.
	 * 
	 * @return the selected scope.
	 */
	public int getSelectedScope() {

		if (rbtnSource.isSelected()) {
			return WordFinder.SCOPE_SOURCE;
		} else {
			return WordFinder.SCOPE_TARGET;
		}
	}
}
