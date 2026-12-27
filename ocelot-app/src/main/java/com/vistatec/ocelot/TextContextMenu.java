package com.vistatec.ocelot;

import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

import com.vistatec.ocelot.events.ConcordanceSearchEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.freme.gui.NewLinkedDataDialog;
import com.vistatec.ocelot.segment.model.OcelotSegment;

public class TextContextMenu extends JPopupMenu implements ActionListener {

	/**
	 * 
	 */
	private static final long serialVersionUID = -255396661863113048L;

	private JMenuItem mnuConcordance;
	
	private OcelotEventQueue eventQueue;
	
	private String selectedText;
	
	/**
	 * @param segment the segment the text is selected in
	 * @param offset where the selection starts in the segment's text
	 * @param ownerWindow the window dialogs opened from the menu belong to
	 */
	public TextContextMenu(final OcelotEventQueue eventQueue, final OcelotSegment segment,
			final String selectedText, final int offset, final boolean target, final Window ownerWindow) {
		
		this.eventQueue = eventQueue;
		this.selectedText = selectedText;
		buildMenu(target);
		JMenuItem addLinkedData = new JMenuItem("Add Linked Data");
		addLinkedData.addActionListener(e -> new NewLinkedDataDialog(ownerWindow, selectedText,
				offset, segment, target, eventQueue).open());
		add(addLinkedData);
	}
	
	private void buildMenu(boolean target){		
		
		if(!target){		
			mnuConcordance = new JMenuItem("Concordance Search");		
			mnuConcordance.addActionListener(this);		
			add(mnuConcordance);		
		}		
				
	}

	@Override
	public void actionPerformed(ActionEvent e) {
		
		if(e.getSource().equals(mnuConcordance)){
			eventQueue.post(new ConcordanceSearchEvent(selectedText));
		}
	}
}
