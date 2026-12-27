package com.vistatec.ocelot.segment.model.okapi;

public class Note {

	public static final String OCELOT_ID_PREFIX = "ocelot-";
	
	public static final String OCELOT_FROM_PROPERTY = "ocelot";
	
	private String id;
	
	private String content;

	/** Who or what wrote a note from another tool: its 1.2 {@code from} or 2.0 {@code category}. */
	private String from;

	public Note() {
    }

	/** A note written by another tool. Ocelot shows it but never changes it. */
	public static Note fromOtherTool(String id, String from, String content) {
		Note note = new Note(id, content);
		note.from = from;
		return note;
	}
	
	public Note(String id, String content) {
		
		this.id = id;
		this.content = content;
    }
	
	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}
	
	/** For another tool's note, who or what wrote it, if the file says; otherwise null. */
	public String getFrom() {
		return from;
	}

	public boolean isOcelotNote(){
		return id != null && id.startsWith(OCELOT_ID_PREFIX);
	}
	
}
