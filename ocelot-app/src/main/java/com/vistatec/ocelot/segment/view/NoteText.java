package com.vistatec.ocelot.segment.view;

import java.util.List;
import java.util.stream.Collectors;

import com.vistatec.ocelot.segment.model.okapi.Note;
import com.vistatec.ocelot.segment.model.okapi.Notes;

/** How notes read in the Notes column. */
final class NoteText {

	private NoteText() {
	}

	/** Other tools' notes, one a line, each led by who wrote it when the file says. */
	static String otherNotes(Notes notes) {
		if (notes == null) {
			return "";
		}
		return otherNotes(notes.getOtherNotes());
	}

	static String otherNotes(List<Note> notes) {
		return notes.stream().map(NoteText::line).collect(Collectors.joining("\n"));
	}

	private static String line(Note note) {
		String text = note.getContent().strip();
		String from = note.getFrom();
		return from == null || from.isBlank() ? text : from.strip() + ": " + text;
	}

	/** Ocelot's own note, the one the user edits; empty if there is none. */
	static String ocelotNote(Notes notes) {
		Note note = notes == null ? null : notes.getOcelotNote();
		return note == null || note.getContent() == null ? "" : note.getContent();
	}
}
