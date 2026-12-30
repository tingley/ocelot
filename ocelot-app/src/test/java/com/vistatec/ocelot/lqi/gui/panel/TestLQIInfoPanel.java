package com.vistatec.ocelot.lqi.gui.panel;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** What the grid editor accepts as a profile reference. */
public class TestLQIInfoPanel {

	@Test
	public void acceptsIris() {
		assertTrue(LQIInfoPanel.isIri(""));
		assertTrue(LQIInfoPanel.isIri("https://themqm.org/mqm-pillars/the-mqm-core-typology/"));
		assertTrue(LQIInfoPanel.isIri("urn:example:qa-model:v2"));
		assertTrue(LQIInfoPanel.isIri("https://example.org/qualité/v1"));
		assertTrue(LQIInfoPanel.isIri("  https://example.org/padded  "));
	}

	@Test
	public void rejectsWhatIsNotOne() {
		assertFalse(LQIInfoPanel.isIri("my quality model"));
		assertFalse(LQIInfoPanel.isIri("http://example.org/a b"));
	}
}
