package com.vistatec.ocelot.its.view;

import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.WindowListener;
import java.util.Calendar;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Set;

import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.LQIEditEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.model.LQIErrorCategory;
import com.vistatec.ocelot.lqi.model.LQIGridConfigurations;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.lqi.model.LQISeverity;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.ui.WindowSizing;

public class LanguageQualityIssuePropsPanel extends JPanel implements
        ActionListener, Runnable {
	private static final long serialVersionUID = 4489879495975477888L;

	private static final Logger LOG = LoggerFactory
	        .getLogger(LanguageQualityIssuePropsPanel.class);

	private OcelotEventQueue eventQueue;

	private LQIGridConfigurations lqiGrid;

	private static final int ROW_GAP = 3;
	private static final int LABEL_GAP = 12;
	private boolean enabled = true;

	private OcelotSegment selectedSeg;

	private LanguageQualityIssue selectedLQI;

	private String prevType, prevComment;
	private LQISeverity prevSeverity;

	/**
	 * Values added to the type and severity lists only because the issue
	 * shown has them and the active grid doesn't, so saving keeps them.
	 */
	private final Set<Object> notInGrid = Collections.newSetFromMap(new IdentityHashMap<>());
	private String prevProfile;
	private boolean prevEnabled;

	private JComboBox<String> typeList;

	private JComboBox<LQISeverity> severityList;

	private JTextArea commentContent;

	/** The quality model's IRI: the grid's for a new issue, or the issue's own. */
	private JLabel profileRef;

	private JRadioButton enabledTrue;

	private JRadioButton enabledFalse;

	private JFrame frame;

	private WindowListener windowListener;

	private JButton btnSave;

	private JButton btnCancel;

	private JLabel segmentLabel;

	private JLabel segmentId;

	private JLabel typeLabel;

	private JLabel commentLabel;

	private JLabel severityLabel;

	private JLabel profileLabel;

	private JLabel enabledLabel;

	private JScrollPane commentScroll;

	public LanguageQualityIssuePropsPanel(OcelotEventQueue eventQueue,
	        LQIGridConfigurations lqiGrid) {

		this.eventQueue = eventQueue;
		this.lqiGrid = lqiGrid;
		makePanel();
	}

	private void makePanel() {
		setLayout(new GridBagLayout());
		setBorder(new EmptyBorder(10, 10, 10, 10));

		// Add UI Components from top to bottom
		addTranslationSegment();
		addType();
		addComments();
		addSeverity();
		addProfileReference();
		addEnabled();
		addSave();

	}

	/** Where a row's label goes: lined up with the field beside it. */
	private static GridBagConstraints label(int row, boolean multiline) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = row;
		c.anchor = multiline ? GridBagConstraints.FIRST_LINE_START : GridBagConstraints.LINE_START;
		// A multi-line field's first line is a little below its top.
		c.insets = new Insets(ROW_GAP + (multiline ? 3 : 0), 0, ROW_GAP, LABEL_GAP);
		return c;
	}

	/** Where a row's field goes: filling the column's width, or not. */
	private static GridBagConstraints field(int row, int fill) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 1;
		c.gridy = row;
		c.anchor = GridBagConstraints.LINE_START;
		c.fill = fill;
		c.weightx = 1;
		c.weighty = fill == GridBagConstraints.BOTH ? 1 : 0;
		c.insets = new Insets(ROW_GAP, 0, ROW_GAP, 0);
		return c;
	}

	/** The field's preferred size is also as small as it gets. */
	private static <T extends JComponent> T noSmallerThanPreferred(T field) {
		field.setMinimumSize(field.getPreferredSize());
		return field;
	}

	private void addTranslationSegment() {
		segmentLabel = new JLabel("Segment #: ");
		add(segmentLabel, label(0, false));

		segmentId = new JLabel();
		add(segmentId, field(0, GridBagConstraints.NONE));
	}

	private void addType() {
		typeLabel = new JLabel("Type: ");
		add(typeLabel, label(1, false));

		typeList = new JComboBox<String>();
		if (lqiGrid != null ) {
			LQIGridConfiguration activeConf = lqiGrid.getActiveConfiguration();
			if(activeConf != null && activeConf.getErrorCategories() != null){
				
				String[] types = new String[activeConf.getErrorCategories().size()];
				int i = 0;
				for (LQIErrorCategory errCat : activeConf.getErrorCategories()) {
					types[i++] = errCat.getName();
				}
				typeList.setModel(new DefaultComboBoxModel<>(types));
			}
		}
		typeList.setRenderer(new NotInGridRenderer());
		add(typeList, field(1, GridBagConstraints.NONE));
	}

	private void addComments() {
		commentLabel = new JLabel("Comment: ");
		add(commentLabel, label(2, true));

		commentContent = new JTextArea(5, 15);
		commentContent.setEditable(true);
		commentContent.setLineWrap(true);
		commentScroll = new JScrollPane(commentContent);
		add(noSmallerThanPreferred(commentScroll), field(2, GridBagConstraints.BOTH));
	}

	private void addSeverity() {
		severityLabel = new JLabel("Severity: ");
		add(severityLabel, label(3, false));

		severityList = new JComboBox<>();
		if (lqiGrid != null ) {
			LQIGridConfiguration activeConf = lqiGrid.getActiveConfiguration();
			if(activeConf != null && activeConf.getSeverities() != null){
				
				severityList.setModel(new DefaultComboBoxModel<>(activeConf
						.getSeverities().toArray(
								new LQISeverity[activeConf.getSeverities().size()])));
			}
		}
		severityList.setRenderer(new NotInGridRenderer());
		add(severityList, field(3, GridBagConstraints.NONE));
	}

	private void addProfileReference() {
		profileLabel = new JLabel("Profile Reference: ");
		add(profileLabel, label(4, false));

		// TODO: IRI validation?
		profileRef = new JLabel();
		profileRef.setToolTipText("The quality model the issue is filed under (ITS profile reference). "
				+ "New issues get the active LQI grid's.");
		showProfile(activeGridProfile());
		add(profileRef, field(4, GridBagConstraints.NONE));
	}

	private void addEnabled() {
		enabledLabel = new JLabel("Enabled: ");
		add(enabledLabel, label(5, false));

		enabledTrue = new JRadioButton("Yes");
		enabledTrue.setSelected(true);
		enabledTrue.addActionListener(this);

		enabledFalse = new JRadioButton("No");
		enabledFalse.addActionListener(this);

		ButtonGroup group = new ButtonGroup();
		group.add(enabledTrue);
		group.add(enabledFalse);

		// No gaps of its own, so the buttons line up with the other fields.
		JPanel enabledPanel = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		enabledPanel.add(enabledTrue);
		enabledPanel.add(Box.createHorizontalStrut(LABEL_GAP));
		enabledPanel.add(enabledFalse);
		add(enabledPanel, field(5, GridBagConstraints.NONE));
	}

	private void addSave() {

		KeyListener enter = new KeyListener() {
			@Override
			public void keyTyped(KeyEvent ke) {
			}

			@Override
			public void keyPressed(KeyEvent ke) {
			}

			@Override
			public void keyReleased(KeyEvent ke) {
				if (ke.getKeyCode() == KeyEvent.VK_ENTER) {
					if (ke.getSource().equals(btnSave)) {
						btnSave.doClick();
					} else {
						btnCancel.doClick();
					}
				}
			}
		};

		btnSave = new JButton("Save");
		btnSave.addActionListener(this);
		btnSave.addKeyListener(enter);
		btnSave.setEnabled(selectedSeg != null);

		btnCancel = new JButton("Cancel");
		btnCancel.addActionListener(this);
		btnCancel.addKeyListener(enter);

		JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.TRAILING, LABEL_GAP / 2, 0));
		actionPanel.add(btnSave);
		actionPanel.add(btnCancel);
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = 6;
		c.gridwidth = 2;
		c.anchor = GridBagConstraints.LINE_END;
		c.insets = new Insets(3 * ROW_GAP, 0, 0, 0);
		add(actionPanel, c);
	}

	/** The active LQI grid's profile reference, or null. */
	private String activeGridProfile() {
		LQIGridConfiguration active = lqiGrid != null ? lqiGrid.getActiveConfiguration() : null;
		return active != null ? active.getProfileReference() : null;
	}

	private void showProfile(String profile) {
		profileRef.setText(profile != null ? profile : "None");
	}

	public void resetForm() {
		// if (!setType(prevType)) {
		// typeList.setSelectedIndex(0);
		// }
		setType(prevType);
		commentContent.setText(prevComment != null ? prevComment : "");
		// severityRating.setValue(prevSeverity);
		setSeverity(prevSeverity);
		showProfile(addingLQI() ? activeGridProfile() : prevProfile);
		if (prevEnabled) {
			enabledTrue.doClick();
		} else {
			enabledFalse.doClick();
		}
	}

	/**
	 * Selects the issue's type. One the active grid doesn't have (from another
	 * grid, or another tool) is added to the list, so saving doesn't change it.
	 */
	public void setType(String metadataType) {
		forgetNotInGrid(typeList);
		if (metadataType == null) {
			if (typeList.getItemCount() > 0) {
				typeList.setSelectedIndex(0);
			}
			return;
		}
		for (int i = 0; i < typeList.getItemCount(); i++) {
			if (typeList.getItemAt(i).equals(metadataType)) {
				typeList.setSelectedIndex(i);
				return;
			}
		}
		addNotInGrid(typeList, metadataType);
	}

	/**
	 * Selects the issue's severity: the grid's one with that name and score.
	 * Issues read from a file have no severity name (only the score is
	 * written), so for those, the grid's severity with that score. Otherwise
	 * the issue's own severity is added to the list, as for types.
	 */
	private void setSeverity(LQISeverity severity) {
		forgetNotInGrid(severityList);
		if (severity == null) {
			return;
		}
		for (int i = 0; i < severityList.getItemCount(); i++) {
			LQISeverity s = severityList.getItemAt(i);
			if (Objects.equals(s.getName(), severity.getName()) && s.getScore() == severity.getScore()) {
				severityList.setSelectedIndex(i);
				return;
			}
		}
		if (severity.getName() == null) {
			for (int i = 0; i < severityList.getItemCount(); i++) {
				if (severityList.getItemAt(i).getScore() == severity.getScore()) {
					severityList.setSelectedIndex(i);
					return;
				}
			}
		}
		addNotInGrid(severityList, severity);
	}

	private <T> void addNotInGrid(JComboBox<T> list, T value) {
		notInGrid.add(value);
		list.addItem(value);
		list.setSelectedItem(value);
	}

	/** Takes away what was added for the last issue shown. */
	private <T> void forgetNotInGrid(JComboBox<T> list) {
		for (int i = list.getItemCount() - 1; i >= 0; i--) {
			if (notInGrid.remove(list.getItemAt(i))) {
				list.removeItemAt(i);
			}
		}
	}

	/** Marks values that aren't in the active grid. */
	private class NotInGridRenderer extends DefaultListCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getListCellRendererComponent(JList<?> list, Object value, int index,
				boolean isSelected, boolean cellHasFocus) {
			String text = value instanceof LQISeverity sev && sev.getName() == null
					? String.valueOf(sev.getScore())
					: String.valueOf(value);
			if (value != null && notInGrid.contains(value)) {
				text += " (not in the active grid)";
			}
			return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
		}
	}

	@Override
	public void actionPerformed(ActionEvent e) {
		if (e.getSource() == btnCancel) {
			if (addingLQI()) {
				frame.dispose();
			} else {
				resetForm();
			}

		} else if (e.getSource() == btnSave) {
			LanguageQualityIssue lqi = new LanguageQualityIssue();
			lqi.setType(typeList.getSelectedItem().toString());
			lqi.setComment(commentContent.getText());
			lqi.setSeverity(((LQISeverity) severityList.getSelectedItem())
			        .getScore());
			lqi.setSeverityName(((LQISeverity) severityList.getSelectedItem())
			        .getName());
			// A new issue is filed under the active grid's quality model; an
			// existing one keeps whatever it had (perhaps from another tool).
			lqi.setProfileReference(addingLQI() ? activeGridProfile() : prevProfile);
			lqi.setEnabled(enabled);

			if (!selectedSeg.getLQI().isEmpty()) {
				lqi.setIssuesRef(selectedSeg.getLQI().get(0).getIssuesRef());
			} else {
				// TODO: generate unique LQI issues ref
				lqi.setIssuesRef(Calendar.getInstance().getTime().toString());
			}

			if (addingLQI()) {
				eventQueue.post(new LQIAdditionEvent(lqi, selectedSeg));
				frame.dispose();
			} else {
				eventQueue.post(new LQIEditEvent(lqi, this.selectedLQI,
				        selectedSeg, this.selectedLQI));
			}

		} else if (e.getSource() == enabledTrue) {
			enabled = true;
		} else if (e.getSource() == enabledFalse) {
			enabled = false;
		}

	}

	public boolean addingLQI() {
		return frame != null && this.selectedLQI == null;
	}

	public void setWindowListener(WindowListener winodowListener) {
		this.windowListener = winodowListener;
	}

	public void setSegment(OcelotSegment segment) {
		this.selectedSeg = segment;
		btnSave.setEnabled(segment != null);
	}

	public void setMetadata(OcelotSegment selectedSegment,
	        LanguageQualityIssue lqi) {
		setSegment(selectedSegment);
		this.selectedLQI = lqi;

		prevType = lqi.getType();
		prevComment = lqi.getComment();
		prevSeverity = new LQISeverity(lqi.getSeverityName(), lqi.getSeverity());
		prevProfile = lqi.getProfileReference();
		prevEnabled = lqi.isEnabled();

		segmentLabel.setText("Segment #");
		if (selectedSegment != null) {
			segmentId.setText(selectedSegment.getSegmentNumber() + "");
		} else {
			segmentId.setText("");
		}

		typeLabel.setText("Type");
		setType(prevType);

		commentLabel.setText("Comment");
		commentContent.setText(prevComment);
		commentContent.setVisible(true);

		severityLabel.setText("Severity");
		setSeverity(prevSeverity);

		profileLabel.setText("Profile Reference");
		showProfile(prevProfile);

		enabledLabel.setText("Enabled");
		enabledTrue.setSelected(prevEnabled);
		enabledFalse.setSelected(!prevEnabled);
	}

	public void clearDisplay() {
		segmentLabel.setText("");
		segmentId.setText("");
		typeLabel.setText("");
		typeList.setVisible(false);
		commentLabel.setText("");
		commentContent.setText("");
		commentScroll.setVisible(false);
		severityLabel.setText("");
		profileLabel.setText("");
		profileRef.setText("");
		enabledLabel.setText("");
		enabledTrue.setVisible(false);
		enabledFalse.setVisible(false);
		btnSave.setVisible(false);
		btnCancel.setVisible(false);
	}

	@Override
	public void run() {

		frame = new JFrame("Add Language Quality Issue");
		frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

		frame.getContentPane().add(this);
		if (windowListener != null) {
			frame.addWindowListener(windowListener);
		}
		WindowSizing.sizeToContents(frame);
		frame.setVisible(true);
	}

}
