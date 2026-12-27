package com.vistatec.ocelot.timer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.Duration;
import java.util.Optional;

import org.jmock.Expectations;
import org.jmock.Mockery;
import org.junit.Before;
import org.junit.Test;

import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.xliff.XLIFFDocument;

public class TestReviewTimeController {
	private Mockery mockery;
	private JsonConfigService config;
	private XLIFFDocument doc;
	private TestReviewTimer.ManualClock clock;
	private ReviewTimer timer;

	@Before
	public void setUp() {
		mockery = new Mockery();
		config = mockery.mock(JsonConfigService.class);
		doc = mockery.mock(XLIFFDocument.class);
		clock = new TestReviewTimer.ManualClock();
		timer = new ReviewTimer(clock, Duration.ofMinutes(5));
		mockery.checking(new Expectations() {
			{
				allowing(doc).getRecordedReviewTime();
				will(returnValue(Optional.of(Duration.ofSeconds(100))));
			}
		});
	}

	private ReviewTimeController controller(boolean enabled) {
		mockery.checking(new Expectations() {
			{
				allowing(config).isTrackReviewTime();
				will(returnValue(enabled));
			}
		});
		return new ReviewTimeController(config, timer);
	}

	@Test
	public void offByDefaultLeavesFileAlone() {
		ReviewTimeController c = controller(false);
		c.documentOpened(doc);
		clock.advance(Duration.ofSeconds(30));
		c.segmentActivity(null);
		assertFalse(c.isEnabled());
		assertNull(c.secondsToSave());
	}

	@Test
	public void continuesFromRecordedTime() {
		ReviewTimeController c = controller(true);
		assertNull(c.secondsToSave()); // nothing open
		c.documentOpened(doc);
		clock.advance(Duration.ofSeconds(30));
		c.issueActivity(null);
		assertEquals(Double.valueOf(130), c.secondsToSave());
	}

	@Test
	public void turningOnMidDocumentStartsCounting() throws Exception {
		ReviewTimeController c = controller(false);
		mockery.checking(new Expectations() {
			{
				oneOf(config).saveTrackReviewTime(true);
			}
		});
		c.documentOpened(doc);
		clock.advance(Duration.ofMinutes(1)); // not counted: tracking was off
		c.setEnabled(true);
		assertTrue(c.isEnabled());
		clock.advance(Duration.ofSeconds(20));
		c.segmentActivity(null);
		assertEquals(Double.valueOf(120), c.secondsToSave());
		mockery.assertIsSatisfied();
	}

	@Test
	public void turningOffStopsCounting() throws Exception {
		ReviewTimeController c = controller(true);
		mockery.checking(new Expectations() {
			{
				oneOf(config).saveTrackReviewTime(false);
			}
		});
		c.documentOpened(doc);
		clock.advance(Duration.ofSeconds(10));
		c.setEnabled(false);
		assertNull(c.secondsToSave());
		assertEquals(Duration.ofSeconds(110), c.elapsed());
		mockery.assertIsSatisfied();
	}

	@Test
	public void formatsHoursMinutesSeconds() {
		assertEquals("0:00:05", ReviewTimeController.format(Duration.ofSeconds(5)));
		assertEquals("1:02:03", ReviewTimeController.format(Duration.ofSeconds(3723)));
	}
}
