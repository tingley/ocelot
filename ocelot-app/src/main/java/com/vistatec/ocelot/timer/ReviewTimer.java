package com.vistatec.ocelot.timer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Measures time spent actively reviewing a document.
 * <p>
 * Time counts from one user action to the next, as long as the gap is no
 * longer than the idle timeout. A longer gap (the user went to lunch) counts
 * for nothing, so the timer needs no explicit pause button.
 * <p>
 * Thread-safe. Doesn't depend on Swing or the event bus, so it can be tested
 * with a fixed clock.
 */
public class ReviewTimer {
	public static final Duration DEFAULT_IDLE_TIMEOUT = Duration.ofMinutes(5);

	private final Clock clock;
	private final Duration idleTimeout;

	/** Time counted so far, including time recorded in the file before opening. */
	private Duration counted = Duration.ZERO;
	/** Time of the last user action; null when no document is being timed. */
	private Instant lastActivity;

	public ReviewTimer() {
		this(Clock.systemUTC(), DEFAULT_IDLE_TIMEOUT);
	}

	public ReviewTimer(Clock clock, Duration idleTimeout) {
		this.clock = clock;
		this.idleTimeout = idleTimeout;
	}

	/**
	 * Starts timing a document.
	 *
	 * @param alreadyRecorded time stored in the document by earlier sessions
	 */
	public synchronized void start(Duration alreadyRecorded) {
		counted = alreadyRecorded;
		lastActivity = clock.instant();
	}

	/** Stops timing; {@link #elapsed()} keeps the final total. */
	public synchronized void stop() {
		if (lastActivity != null) {
			counted = counted.plus(activeGap(clock.instant()));
			lastActivity = null;
		}
	}

	public synchronized boolean isRunning() {
		return lastActivity != null;
	}

	/** The user did something. Ignored when not running. */
	public synchronized void userActivity() {
		if (lastActivity != null) {
			Instant now = clock.instant();
			counted = counted.plus(activeGap(now));
			lastActivity = now;
		}
	}

	/**
	 * Total review time: what was recorded before plus what has been counted
	 * since {@link #start}, including the current gap if the user isn't idle
	 * yet.
	 */
	public synchronized Duration elapsed() {
		return lastActivity == null ? counted : counted.plus(activeGap(clock.instant()));
	}

	/** True when running and no user action has happened within the idle timeout. */
	public synchronized boolean isIdle() {
		return lastActivity != null
				&& Duration.between(lastActivity, clock.instant()).compareTo(idleTimeout) > 0;
	}

	private Duration activeGap(Instant now) {
		Duration gap = Duration.between(lastActivity, now);
		return gap.compareTo(idleTimeout) <= 0 ? gap : Duration.ZERO;
	}
}
