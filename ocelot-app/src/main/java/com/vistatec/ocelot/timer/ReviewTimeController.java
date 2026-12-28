package com.vistatec.ocelot.timer;

import java.awt.Color;
import java.time.Duration;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

import com.google.common.eventbus.Subscribe;
import com.google.inject.Inject;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.events.LQIEvent;
import com.vistatec.ocelot.events.SegmentEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.xliff.XLIFFDocument;

/**
 * Optional review time tracking (View &gt; Track Review Time), off by default.
 * When on, measures time spent on the open document, continuing from the time
 * recorded in the file, and shows it in the toolbar. On save, the total is
 * written to the file (XLIFF 1.2 only, as a {@code review_time} count group).
 * When off, a file's recorded time is left as it is.
 */
public class ReviewTimeController implements OcelotEventQueueListener {

	private final JsonConfigService configService;
	private final ReviewTimer timer;
	private boolean enabled;
	private boolean documentOpen;

	private JLabel label;
	private javax.swing.Timer refresh;

	@Inject
	public ReviewTimeController(JsonConfigService configService) {
		this(configService, new ReviewTimer());
	}

	ReviewTimeController(JsonConfigService configService, ReviewTimer timer) {
		this.configService = configService;
		this.timer = timer;
		this.enabled = configService.isTrackReviewTime();
	}

	public boolean isEnabled() {
		return enabled;
	}

	/** Turns tracking on or off, and saves the preference. */
	public void setEnabled(boolean enabled) throws TransferException {
		if (enabled == this.enabled) {
			return;
		}
		configService.saveTrackReviewTime(enabled);
		this.enabled = enabled;
		if (documentOpen) {
			if (enabled) {
				timer.start(timer.elapsed()); // continue from where it stopped
			} else {
				timer.stop();
			}
		}
		updateWidget();
	}

	public void documentOpened(XLIFFDocument document) {
		documentOpen = true;
		timer.start(document.getRecordedReviewTime().orElse(Duration.ZERO));
		if (!enabled) {
			timer.stop();
		}
		updateWidget();
	}

	/**
	 * Seconds to write into the file on save, or null to leave the file's
	 * recorded time unchanged (tracking is off).
	 */
	public Double secondsToSave() {
		return enabled && documentOpen ? (double) timer.elapsed().getSeconds() : null;
	}

	Duration elapsed() {
		return timer.elapsed();
	}

	@Subscribe
	public void segmentActivity(SegmentEvent e) {
		timer.userActivity();
	}

	@Subscribe
	public void issueActivity(LQIEvent e) {
		timer.userActivity();
	}

	/** The toolbar widget. Call on the event thread. */
	public JComponent widget() {
		if (label == null) {
			label = new JLabel("", SwingConstants.LEFT);
			label.setToolTipText("<html>Time spent reviewing this document, including earlier sessions.<br>"
					+ "Pauses after " + ReviewTimer.DEFAULT_IDLE_TIMEOUT.toMinutes()
					+ " minutes without activity.</html>");
			refresh = new javax.swing.Timer(1000, e -> updateWidget());
			refresh.start();
			updateWidget();
		}
		return label;
	}

	private void updateWidget() {
		if (label == null) {
			return;
		}
		label.setVisible(enabled);
		if (!enabled) {
			return;
		}
		boolean idle = timer.isIdle() || !documentOpen;
		label.setText("Review time " + format(timer.elapsed()) + (timer.isIdle() ? " (paused)" : ""));
		Color normal = UIManager.getColor("Label.foreground");
		Color dimmed = UIManager.getColor("Label.disabledForeground");
		label.setForeground(idle && dimmed != null ? dimmed : normal);
	}

	static String format(Duration d) {
		long s = d.getSeconds();
		return String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
	}
}
