package com.vistatec.ocelot.lqi.gui.window;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

import com.vistatec.ocelot.lqi.LQIGridController;
import com.vistatec.ocelot.lqi.LQIKeyEventHandler;
import com.vistatec.ocelot.lqi.LQIKeyEventManager;
import com.vistatec.ocelot.lqi.gui.LQIGridButton;
import com.vistatec.ocelot.lqi.gui.LQIGridTableHelper;
import com.vistatec.ocelot.lqi.gui.LQIGridTableModel;
import com.vistatec.ocelot.lqi.gui.panel.LQIGridTableContainer;
import com.vistatec.ocelot.lqi.model.LQIGridConfigurations;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;

/**
 * This dialog displays the LQI Grid. It lets users create new Language Quality Issues for the selected segment.
 */
public class LQIGridDialogView extends JDialog implements Runnable, ActionListener {

	private static final long serialVersionUID = -8122056085897056836L;

	/** Dialog title. */
	private static final String TITLE = "LQI Grid";
	
	private JButton btnManageConf;
	
	private JButton btnClose;
	
	private JLabel txtConfigName;

	/** The active grid's profile reference: cut short with "..." if long. */
	private JLabel profileRef;
	
	private LQIGridController controller;
	
	private LQIGridConfiguration activeConfiguration;
	
	private LQIKeyEventHandler lqiGridKeyEventHandler;
	
	private LQIGridTableHelper tableHelper;
	
	private LQIGridTableContainer tableContainer;
	
	private boolean showManageConfBtn;
	
	
	public LQIGridDialogView(Window owner, LQIGridController controller,
	        LQIGridConfigurations lqiGrid, boolean showManageConfBtn ) {
	
		super(owner);
		setModal(false);
		this.controller = controller;
		activeConfiguration = lqiGrid.getActiveConfiguration();
		tableHelper = new LQIGridTableHelper(controller.getPlatformSupport());
		this.showManageConfBtn = showManageConfBtn;
		
	}

	
	/**
	 * Initializes the dialog.
	 */
	private void init() {

		lqiGridKeyEventHandler = new LQIKeyEventHandler(controller,
		        getRootPane());
		LQIKeyEventManager.getInstance().addKeyEventHandler(
		        lqiGridKeyEventHandler);
		lqiGridKeyEventHandler.load(activeConfiguration);
		String title = TITLE;
		setTitle(title);
		setResizable(false);
		add(getTopPanel(), BorderLayout.NORTH);
		add(getCenterComponent(), BorderLayout.CENTER);
		add(getBottomComponent(), BorderLayout.SOUTH);
		tableContainer.setTableSize();
		setLocationRelativeTo(getOwner());
	}
	
	
	
	
	private Component getBottomComponent() {
		
		JPanel bottomPanel = new JPanel();
		bottomPanel.setLayout(new BoxLayout(bottomPanel, BoxLayout.X_AXIS));
		btnClose = new JButton("Close");
		btnClose.addActionListener(this);
		bottomPanel.add(btnClose);
		btnManageConf = new JButton("Manage Configurations");
		btnManageConf.addActionListener(this);
		bottomPanel.add(Box.createRigidArea(new Dimension(1, 50)));
		bottomPanel.add(Box.createHorizontalStrut(10));
		bottomPanel.add(btnManageConf);
		bottomPanel.add(Box.createHorizontalGlue());
		bottomPanel.add(btnClose);
		bottomPanel.add(Box.createHorizontalStrut(10));
		btnManageConf.setVisible(showManageConfBtn);
		
	    return bottomPanel;
    }


	private Component getTopPanel() {
		
		JPanel topPanel = new JPanel(new GridBagLayout());
		topPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
		// A label, not a read-only text field: no caret. Change it in Manage Configurations.
		txtConfigName = new JLabel(activeConfiguration.getName());
		txtConfigName.setFont(txtConfigName.getFont().deriveFont(Font.PLAIN));
		// Asks for no width of its own, so a long reference doesn't widen the
		// window: it gets what's left, and a JLabel cuts what doesn't fit.
		profileRef = new JLabel() {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				return new Dimension(0, super.getPreferredSize().height);
			}
		};
		showProfileReference();

		GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.LINE_START;
		c.insets = new Insets(0, 0, 0, 10);
		topPanel.add(new JLabel("Configuration:"), c);
		topPanel.add(txtConfigName, c);
		c.insets = new Insets(0, 20, 0, 10);
		topPanel.add(new JLabel("Profile Reference:"), c);
		c.insets = new Insets(0, 0, 0, 0);
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		topPanel.add(profileRef, c);
		return topPanel;
	}

	/** Shows the active grid's profile reference, or that it has none. */
	private void showProfileReference() {
		String ref = activeConfiguration.getProfileReference();
		// Like the configuration name: a value, not a label.
		Font plain = txtConfigName.getFont();
		if (ref == null) {
			profileRef.setText("No reference set");
			profileRef.setFont(plain.deriveFont(Font.ITALIC));
			profileRef.setToolTipText(
					"Issues filed with this grid don't name a quality model. Set one in Manage Configurations.");
		} else {
			profileRef.setText(ref);
			profileRef.setFont(plain);
			profileRef.setToolTipText(ref);
		}
	}
	
	private Component getCenterComponent() {
		
		Action annotationAction = new AbstractAction() {
			
            private static final long serialVersionUID = 5854460573789976997L;

			@Override
			public void actionPerformed(ActionEvent e) {
				LQIGridButton button = (LQIGridButton) e.getSource();
				int severityIndex = button.getSeverityColumn()
				        - tableHelper.getLqiTableModel()
				                .getSeverityColsStartIndex();
				double severity = activeConfiguration.getSeverities()
				        .get(severityIndex).getScore();
				String severityName = activeConfiguration.getSeverities()
				        .get(severityIndex).getName();
				String categoryName = tableHelper
				        .getLqiTable()
				        .getValueAt(
				                button.getCategoryRow(),
				                tableHelper.getLqiTableModel()
				                        .getErrorCategoryColumn())
				        .toString();
				controller.createNewLqi(categoryName, severity,
				        severityName);
			}
		};
		tableContainer = new LQIGridTableContainer(activeConfiguration, tableHelper, annotationAction, LQIGridTableModel.ISSUES_ANNOTS_MODE);
		
	    return tableContainer;
	    
    }
	
	public void replaceActiveConfiguration(LQIGridConfiguration lqiGridConf){
		
		//new active configuration selected
		if (!activeConfiguration.equals(lqiGridConf)) {
			activeConfiguration = lqiGridConf;
			txtConfigName.setText(lqiGridConf.getName());
			showProfileReference();
			tableContainer.replaceConfiguration(lqiGridConf);
			repaint();
			revalidate();
			//name of the active configuration changed
		} else if (!txtConfigName.getText().equals(lqiGridConf.getName())) {
			txtConfigName.setText(lqiGridConf.getName());
			showProfileReference();
			repaint();
		}
		
	}
	
	/**
	 * Shows the active grid as it is now. Editing a grid replaces it with an
	 * edited copy, so look it up again rather than redraw the one we had.
	 */
	public void refresh(){
		LQIGridConfiguration current = controller.activeGrid();
		if (current != null && current != activeConfiguration) {
			activeConfiguration = current;
			tableContainer.replaceConfiguration(current);
		} else {
			tableContainer.refresh();
		}
		txtConfigName.setText(activeConfiguration.getName());
		showProfileReference();
		revalidate();
		repaint();
	}


	
	@Override
	public void run() {
		init();
		setVisible(true);
	}
	

	public boolean canCreateIssue(){
		
		return !controller.isOcelotEditing() && !tableContainer.isEditingCommentColumn();
	}

	/**
	 * Gets the comment for a specific category.
	 * 
	 * @param errorCategory
	 *            the error category
	 * @return the comment
	 */
	public String getCommentForCategory(String errorCategory) {

		return tableContainer.getCommentByCategory(errorCategory);
	}
	
	public void clearCommentCellForCategory(String category){
		
		tableContainer.clearCommentCellForCategory(category);
	}

	public LQIGridConfiguration getLqiConfiguration(){
		
		return activeConfiguration;
	}
	
	@Override
    public void actionPerformed(ActionEvent e) {
	    	
		if(e.getSource().equals(btnClose)){
			controller.closeActiveDialog();
		} else if (e.getSource().equals(btnManageConf)){
			controller.manageConfigurations();
		}
    }

}

