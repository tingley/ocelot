package com.vistatec.ocelot.segment.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import com.vistatec.ocelot.segment.model.okapi.Note;
import com.vistatec.ocelot.segment.model.okapi.Notes;
import com.vistatec.ocelot.segment.view.SegmentTextCell.WhitespaceMark;

public class TestNoteText {

	@Test
	public void otherNotesAndOwnNoteAreSeparate() {
		Notes notes = new Notes();
		notes.add(Note.fromOtherTool(null, "developer", " Greeting \n"));
		notes.add(Note.fromOtherTool("n2", null, "Max 10 characters"));
		assertEquals("developer: Greeting\nMax 10 characters", NoteText.otherNotes(notes));
		assertEquals("", NoteText.ocelotNote(notes));

		notes.editNote("Reviewed", "1");
		assertEquals("Reviewed", NoteText.ocelotNote(notes));
		assertEquals("other notes are untouched", 2, notes.getOtherNotes().size());
		notes.editNote("", "1");
		assertEquals(2, notes.size());
		assertNull(notes.getOcelotNote());

		assertEquals("", NoteText.otherNotes((Notes) null));
		assertEquals("", NoteText.ocelotNote(null));
	}

	@Test
	public void whitespaceMarks() {
		assertEquals(WhitespaceMark.SPACE, WhitespaceMark.of(' '));
		assertEquals(WhitespaceMark.OTHER_SPACE, WhitespaceMark.of('\u00A0'));
		assertEquals(WhitespaceMark.OTHER_SPACE, WhitespaceMark.of('\u3000'));
		assertEquals(WhitespaceMark.TAB, WhitespaceMark.of('\t'));
		assertEquals(WhitespaceMark.LINE_BREAK, WhitespaceMark.of('\n'));
		assertNull(WhitespaceMark.of('a'));
		assertNull("zero-width space isn't a space character", WhitespaceMark.of('\u200B'));
	}
}
