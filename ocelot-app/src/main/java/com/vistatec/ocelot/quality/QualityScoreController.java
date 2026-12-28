package com.vistatec.ocelot.quality;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.eventbus.Subscribe;
import com.google.inject.Inject;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.LqiJsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.events.LQIConfigurationSelectionChangedEvent;
import com.vistatec.ocelot.events.LQIConfigurationsChangedEvent;
import com.vistatec.ocelot.events.LQIEvent;
import com.vistatec.ocelot.events.OpenFileEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.segment.model.BaseSegmentVariant;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.SegmentVariant;

/**
 * The optional quality score (View &gt; Show Quality Score), off by default.
 * When on, the toolbar shows the open document's score under the active LQI
 * grid configuration, with a breakdown in its tooltip, and keeps it up to date
 * as issues change. It never interrupts: a score below the threshold is only
 * shown as such.
 */
public class QualityScoreController implements OcelotEventQueueListener {

	private static final Logger LOG = LoggerFactory.getLogger(QualityScoreController.class);

	private final JsonConfigService configService;
	private final QualityScorer scorer;
	private boolean enabled;

	private LQIGridConfiguration grid;
	private List<OcelotSegment> segments;
	private int wordCount;

	private JLabel label;
	private boolean refreshPending;

	@Inject
	public QualityScoreController(JsonConfigService configService, LqiJsonConfigService lqiConfigService) {
		this(configService, readActiveGrid(lqiConfigService), new DefaultQualityScorer());
	}

	QualityScoreController(JsonConfigService configService, LQIGridConfiguration grid, QualityScorer scorer) {
		this.configService = configService;
		this.grid = grid;
		this.scorer = scorer;
		this.enabled = configService.isShowQualityScore();
	}

	/** Reads the active LQI grid configuration, or null if it can't be read. */
	public static LQIGridConfiguration readActiveGrid(LqiJsonConfigService lqiConfigService) {
		try {
			return lqiConfigService.readLQIConfig().getActiveConfiguration();
		} catch (TransferException | RuntimeException e) {
			LOG.warn("Couldn't read the LQI grid configuration; no quality score until one is selected", e);
			return null;
		}
	}

	public boolean isEnabled() {
		return enabled;
	}

	/** The active LQI grid configuration, or null if none could be read. */
	public LQIGridConfiguration activeGrid() {
		return grid;
	}

	/** Turns the score on or off, and saves the preference. */
	public void setEnabled(boolean enabled) throws TransferException {
		if (enabled == this.enabled) {
			return;
		}
		configService.saveShowQualityScore(enabled);
		this.enabled = enabled;
		refresh();
	}

	/** The open document's score, if the score is on and there is one. */
	public Optional<QualityScore> currentScore() {
		if (!enabled || segments == null || grid == null) {
			return Optional.empty();
		}
		return Optional.of(scorer.score(grid, wordCount, issues()));
	}

	private List<LanguageQualityIssue> issues() {
		List<LanguageQualityIssue> issues = new ArrayList<>();
		for (OcelotSegment s : segments) {
			if (s.getLQI() != null) {
				issues.addAll(s.getLQI());
			}
		}
		return issues;
	}

	/** Words in the source text of every segment: the sample size. */
	static int countSourceWords(List<OcelotSegment> segments) {
		int words = 0;
		for (OcelotSegment s : segments) {
			SegmentVariant source = s.getSource();
			String text = source instanceof BaseSegmentVariant b ? b.getPlainText() : source.getDisplayText();
			words += WordCounter.count(text);
		}
		return words;
	}

	@Subscribe
	public void documentOpened(OpenFileEvent e) {
		segments = e.getDocument().getSegments();
		wordCount = countSourceWords(segments);
		refresh();
	}

	@Subscribe
	public void issuesChanged(LQIEvent e) {
		refresh();
	}

	@Subscribe
	public void gridSelected(LQIConfigurationSelectionChangedEvent e) {
		grid = e.getNewSelectedConfiguration();
		refresh();
	}

	@Subscribe
	public void gridsSaved(LQIConfigurationsChangedEvent e) {
		if (e.getLqiGridSavedConfigurations() != null) {
			grid = e.getLqiGridSavedConfigurations().getActiveConfiguration();
		}
		refresh();
	}

	/**
	 * Updates the widget once the current event has been handled, so the
	 * change it announces has been applied to the segments.
	 */
	private void refresh() {
		if (label == null || refreshPending) {
			return;
		}
		refreshPending = true;
		SwingUtilities.invokeLater(() -> {
			refreshPending = false;
			updateWidget();
		});
	}

	/** The toolbar widget. Call on the event thread. */
	public JComponent widget() {
		if (label == null) {
			label = new JLabel("", SwingConstants.LEFT);
			updateWidget();
		}
		return label;
	}

	private void updateWidget() {
		Optional<QualityScore> score;
		try {
			score = currentScore();
		} catch (RuntimeException e) {
			LOG.warn("Couldn't compute the quality score", e);
			score = Optional.empty();
		}
		label.setVisible(score.isPresent());
		score.ifPresent(s -> {
			label.setText(text(s));
			label.setToolTipText(tooltip(s));
		});
	}

	static String text(QualityScore s) {
		if (s.score().isEmpty()) {
			return "Quality: no words to score";
		}
		String text = "Quality " + format(s.score().getAsDouble());
		if (s.threshold() > 0) {
			text += s.meetsThreshold() ? " (threshold " + format(s.threshold()) + ")"
					: " (below threshold " + format(s.threshold()) + ")";
		}
		return text;
	}

	static String tooltip(QualityScore s) {
		StringBuilder html = new StringBuilder("<html>Quality score under \"").append(escape(s.gridName()))
				.append("\": 100 &times; (1 &minus; penalty points / words)<br>")
				.append(s.wordCount()).append(" source words, ").append(format(s.penalty()))
				.append(" penalty points");
		for (QualityScore.Category c : s.categories()) {
			html.append("<br>&nbsp;&nbsp;").append(escape(c.name())).append(": ").append(c.issues())
					.append(c.issues() == 1 ? " issue, " : " issues, ").append(format(c.penalty()))
					.append(" points");
		}
		if (s.unscoredIssues() > 0) {
			html.append("<br>").append(s.unscoredIssues()).append(s.unscoredIssues() == 1 ? " issue isn't" : " issues aren't")
					.append(" scored (category or severity not in the grid)");
		}
		return html.append("</html>").toString();
	}

	private static String format(double d) {
		return d == Math.rint(d) ? String.valueOf((long) d) : String.format("%.1f", d);
	}

	private static String escape(String s) {
		return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
