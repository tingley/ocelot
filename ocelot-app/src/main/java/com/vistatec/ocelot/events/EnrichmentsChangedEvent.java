package com.vistatec.ocelot.events;

import com.vistatec.ocelot.events.api.OcelotEvent;
import com.vistatec.ocelot.segment.model.OcelotSegment;

/**
 * Enrichments (linked data, terms) were added to or removed from a segment, so
 * the document has changes to save.
 */
public class EnrichmentsChangedEvent implements OcelotEvent {
	private final OcelotSegment segment;

	public EnrichmentsChangedEvent(OcelotSegment segment) {
		this.segment = segment;
	}

	public OcelotSegment getSegment() {
		return segment;
	}
}
