package com.vistatec.ocelot.segment.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import javax.swing.JTextField;

import org.junit.Test;

public class TestSegmentViewSelection {

	private static JTextField select(int from, int to) {
		JTextField cell = new JTextField("Visit Bray today.");
		cell.getCaret().setDot(from);
		cell.getCaret().moveDot(to);
		assertEquals("Bray", cell.getSelectedText());
		return cell;
	}

	@Test
	public void forwardSelection() {
		check(select(6, 10));
	}

	/** Dragged from right to left: the caret's dot is at the start. */
	@Test
	public void backwardSelection() {
		JTextField cell = select(10, 6);
		assertEquals(10, cell.getCaret().getMark());
		check(cell);
	}

	private static void check(JTextField cell) {
		assertEquals(6, cell.getSelectionStart());
		assertFalse(SegmentView.selectionContains(cell, 5));
		assertTrue(SegmentView.selectionContains(cell, 6));
		assertTrue(SegmentView.selectionContains(cell, 9));
		assertFalse(SegmentView.selectionContains(cell, 10));
	}
}
