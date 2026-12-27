package com.vistatec.ocelot.plugins.samples;

import org.pf4j.Extension;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vistatec.ocelot.plugin.api.DocumentAccess;
import com.vistatec.ocelot.plugin.api.DocumentListener;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot;

/**
 * Logs document and segment events: the smallest useful
 * {@link DocumentListener}. (This replaces the sample of the old
 * {@code SegmentPlugin} type.)
 * <p>
 * Every method has a default, so a listener implements only what it needs.
 * Ocelot calls them on the Swing event thread: do slow work through
 * {@code PluginContext.runInBackground}.
 */
@Extension
public class EventLogger implements DocumentListener {

	private static final Logger LOG = LoggerFactory.getLogger(EventLogger.class);

	@Override
	public String displayName() {
		return "Sample event logger";
	}

	@Override
	public void documentOpened(DocumentAccess document) {
		LOG.info("Opened {} ({} segments)", document.info().displayName(), document.info().segmentCount());
	}

	@Override
	public void documentSaved(DocumentAccess document) {
		LOG.info("Saved {}", document.info().path());
	}

	@Override
	public void documentClosing(DocumentAccess document) {
		LOG.info("Closing {}", document.info().displayName());
	}

	@Override
	public void segmentEntered(SegmentSnapshot segment) {
		LOG.info("Entered segment {}", segment.number());
	}

	@Override
	public void segmentExited(SegmentSnapshot segment) {
		LOG.info("Left segment {}: {}", segment.number(),
				segment.target().map(SegmentSnapshot.Text::plain).orElse("(no target)"));
	}
}
