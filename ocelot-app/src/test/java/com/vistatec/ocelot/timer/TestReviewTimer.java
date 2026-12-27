package com.vistatec.ocelot.timer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.Before;
import org.junit.Test;

public class TestReviewTimer {

	/** A clock the test moves by hand. */
	static class ManualClock extends Clock {
		private Instant now = Instant.parse("2026-01-01T00:00:00Z");

		void advance(Duration d) {
			now = now.plus(d);
		}

		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneId.of("UTC");
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
	}

	private ManualClock clock;
	private ReviewTimer timer;

	@Before
	public void setUp() {
		clock = new ManualClock();
		timer = new ReviewTimer(clock, Duration.ofMinutes(5));
	}

	@Test
	public void countsTimeBetweenActions() {
		timer.start(Duration.ZERO);
		clock.advance(Duration.ofSeconds(30));
		timer.userActivity();
		clock.advance(Duration.ofSeconds(45));
		timer.userActivity();
		assertEquals(Duration.ofSeconds(75), timer.elapsed());
	}

	@Test
	public void includesTimeRecordedEarlier() {
		timer.start(Duration.ofMinutes(10));
		clock.advance(Duration.ofSeconds(20));
		timer.userActivity();
		assertEquals(Duration.ofMinutes(10).plusSeconds(20), timer.elapsed());
	}

	@Test
	public void ignoresGapsLongerThanIdleTimeout() {
		timer.start(Duration.ZERO);
		clock.advance(Duration.ofMinutes(1));
		timer.userActivity();
		clock.advance(Duration.ofHours(2)); // lunch
		assertTrue(timer.isIdle());
		assertEquals(Duration.ofMinutes(1), timer.elapsed());
		timer.userActivity();
		assertFalse(timer.isIdle());
		clock.advance(Duration.ofMinutes(2));
		timer.userActivity();
		assertEquals(Duration.ofMinutes(3), timer.elapsed());
	}

	@Test
	public void elapsedIncludesCurrentGapWhileActive() {
		timer.start(Duration.ZERO);
		clock.advance(Duration.ofSeconds(90));
		assertEquals(Duration.ofSeconds(90), timer.elapsed());
		assertFalse(timer.isIdle());
	}

	@Test
	public void stopFreezesTotal() {
		timer.start(Duration.ZERO);
		clock.advance(Duration.ofSeconds(10));
		timer.stop();
		assertFalse(timer.isRunning());
		clock.advance(Duration.ofMinutes(1));
		timer.userActivity(); // ignored
		assertEquals(Duration.ofSeconds(10), timer.elapsed());
	}

	@Test
	public void restartReplacesTotal() {
		timer.start(Duration.ofMinutes(5));
		clock.advance(Duration.ofSeconds(10));
		timer.start(Duration.ofMinutes(1)); // another document
		assertEquals(Duration.ofMinutes(1), timer.elapsed());
	}
}
