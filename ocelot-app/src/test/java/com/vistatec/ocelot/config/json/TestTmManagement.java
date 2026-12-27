package com.vistatec.ocelot.config.json;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

public class TestTmManagement {
	private final ObjectMapper mapper = new ObjectMapper();

	@Test
	public void missingValuesUseDefaults() throws Exception {
		TmManagement tm = mapper.readValue("{}", TmManagement.class);
		assertEquals(0.75, tm.getFuzzyThreshold(), 0);
		assertEquals(5, tm.getMaxResults());
	}

	@Test
	public void savedValuesWin() throws Exception {
		TmManagement tm = mapper.readValue("{\"fuzzyThreshold\": 0.5, \"maxResults\": 0}", TmManagement.class);
		assertEquals(0.5, tm.getFuzzyThreshold(), 0);
		assertEquals("an explicit 0 is kept", 0, tm.getMaxResults());
		TmManagement again = mapper.readValue(mapper.writeValueAsString(tm), TmManagement.class);
		assertEquals(0.5, again.getFuzzyThreshold(), 0);
	}
}
