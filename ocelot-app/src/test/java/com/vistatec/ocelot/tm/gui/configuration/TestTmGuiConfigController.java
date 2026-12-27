package com.vistatec.ocelot.tm.gui.configuration;

import static org.junit.Assert.assertEquals;

import org.jmock.Expectations;
import org.jmock.Mockery;
import org.junit.Test;

import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.tm.TmManager;

public class TestTmGuiConfigController {

	@Test
	public void startingUpKeepsTheUsersSettings() throws Exception {
		Mockery mockery = new Mockery();
		JsonConfigService cfg = mockery.mock(JsonConfigService.class);
		TmManager tmManager = mockery.mock(TmManager.class);
		mockery.checking(new Expectations() {
			{
				// Constructing the controller must not save anything (it used to
				// save the defaults, overwriting the user's TM settings).
				never(cfg).saveFuzzyThreshold(with(any(Float.class)));
				never(cfg).saveMaxResults(with(any(Integer.class)));
				allowing(cfg).getFuzzyThreshold();
				will(returnValue(0.7));
				allowing(cfg).getMaxResults();
				will(returnValue(12));
			}
		});
		TmGuiConfigController controller = new TmGuiConfigController(tmManager, cfg);
		assertEquals(70, controller.getFuzzyThreshold());
		assertEquals(12, controller.getMaxResults());
		assertEquals(75, controller.getDefaultFuzzyThreshold());
		assertEquals(5, controller.getDefaultMaxResults());
		mockery.assertIsSatisfied();
	}
}
