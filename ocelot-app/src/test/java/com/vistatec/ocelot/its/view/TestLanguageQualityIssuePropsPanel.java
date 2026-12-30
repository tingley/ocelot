package com.vistatec.ocelot.its.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.Before;
import org.junit.Test;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;
import com.vistatec.ocelot.events.LQIEditEvent;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.constants.LQIConstants;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.SimpleSegment;

/**
 * Saving an issue in the issue form keeps its type and severity, even when
 * the active grid doesn't have them.
 */
public class TestLanguageQualityIssuePropsPanel {

	private final List<LanguageQualityIssue> saved = new ArrayList<>();
	private OcelotEventQueue events;
	private LanguageQualityIssuePropsPanel form;
	private OcelotSegment segment;

	public class Recorder implements OcelotEventQueueListener {
		@Subscribe
		public void edited(LQIEditEvent e) {
			saved.add(e.getLQI());
		}
	}

	@Before
	public void setUp() throws Exception {
		events = new EventBusWrapper(new EventBus());
		events.registerListener(new Recorder());
		segment = new SimpleSegment.Builder().segmentNumber(1).source("a").target("b").build();
		// The bundled grid: terminology, style, ..., omission, mistranslation;
		// Minor 1, Major 2, Critical 4.
		SwingUtilities.invokeAndWait(
				() -> form = new LanguageQualityIssuePropsPanel(events, LQIConstants.getDefaultLQIGrid()));
	}

	private LanguageQualityIssue issue(String type, String severityName, double severity) {
		LanguageQualityIssue lqi = new LanguageQualityIssue();
		lqi.setType(type);
		lqi.setSeverityName(severityName);
		lqi.setSeverity(severity);
		lqi.setComment("c");
		segment.addLQI(lqi);
		return lqi;
	}

	private LanguageQualityIssue showAndSave(LanguageQualityIssue lqi) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			form.setMetadata(segment, lqi);
			button(form, "Save").doClick();
		});
		return saved.get(saved.size() - 1);
	}

	private static JButton button(Container c, String text) {
		for (Component k : c.getComponents()) {
			if (k instanceof JButton b && text.equals(b.getText())) {
				return b;
			}
			if (k instanceof Container kc) {
				JButton b = button(kc, text);
				if (b != null) {
					return b;
				}
			}
		}
		return null;
	}

	@Test
	public void anIssueInTheGridIsSavedAsItIs() throws Exception {
		LanguageQualityIssue saved = showAndSave(issue("style", "Critical", 4));
		assertEquals("style", saved.getType());
		assertEquals("Critical", saved.getSeverityName());
		assertEquals(4, saved.getSeverity(), 0);
	}

	@Test
	public void aTypeTheGridDoesntHaveIsKept() throws Exception {
		LanguageQualityIssue saved = showAndSave(issue("accuracy", "Major", 2));
		assertEquals("accuracy", saved.getType());
		assertEquals("Major", saved.getSeverityName());
	}

	@Test
	public void aSeverityTheGridDoesntHaveIsKept() throws Exception {
		LanguageQualityIssue saved = showAndSave(issue("style", "Severe", 50));
		assertEquals("Severe", saved.getSeverityName());
		assertEquals(50, saved.getSeverity(), 0);
	}

	@Test
	public void anIssueReadFromAFileGetsTheGridsSeverityWithItsScore() throws Exception {
		// The severity name isn't written to XLIFF: only the score comes back.
		LanguageQualityIssue saved = showAndSave(issue("omission", null, 2));
		assertEquals("Major", saved.getSeverityName());
		assertEquals(2, saved.getSeverity(), 0);
	}

	@Test
	public void anUnnamedScoreTheGridDoesntHaveIsKept() throws Exception {
		LanguageQualityIssue saved = showAndSave(issue("omission", null, 70));
		assertNull(saved.getSeverityName());
		assertEquals(70, saved.getSeverity(), 0);
	}

	@Test
	public void theNextIssueDoesntSeeTheLastOnesExtraValues() throws Exception {
		int[] gridSizes = new int[2];
		SwingUtilities.invokeAndWait(() -> {
			gridSizes[0] = typeList().getItemCount();
			gridSizes[1] = severityList().getItemCount();
		});
		showAndSave(issue("accuracy", "Severe", 50));
		LanguageQualityIssue saved = showAndSave(issue("terminology", "Minor", 1));
		assertEquals("terminology", saved.getType());
		assertEquals("Minor", saved.getSeverityName());
		SwingUtilities.invokeAndWait(() -> {
			assertEquals(gridSizes[0], typeList().getItemCount());
			assertEquals(gridSizes[1], severityList().getItemCount());
		});
	}

	private javax.swing.JComboBox<?> typeList() {
		return combo(0);
	}

	private javax.swing.JComboBox<?> severityList() {
		return combo(1);
	}

	private javax.swing.JComboBox<?> combo(int n) {
		List<javax.swing.JComboBox<?>> found = new ArrayList<>();
		for (Component k : form.getComponents()) {
			if (k instanceof javax.swing.JComboBox<?> c) {
				found.add(c);
			}
		}
		return found.get(n);
	}
}
