package com.vistatec.ocelot.extensions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TestJsonPluginSettings {
	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	public record Endpoint(String url, int port) {
	}

	@Test
	public void valuesSurviveReload() throws Exception {
		Path file = tmp.getRoot().toPath().resolve("p/settings.json");
		JsonPluginSettings s = new JsonPluginSettings(file);
		assertEquals(Optional.empty(), s.get("a"));
		s.put("a", "1");
		s.putObject("endpoint", new Endpoint("https://example.invalid", 443));
		assertTrue(Files.exists(file));

		JsonPluginSettings again = new JsonPluginSettings(file);
		assertEquals(Optional.of("1"), again.get("a"));
		assertEquals(Optional.of(new Endpoint("https://example.invalid", 443)),
				again.getObject("endpoint", Endpoint.class));
		assertEquals(Set.of("a", "endpoint"), again.keys());

		again.remove("a");
		again.put("endpoint", null);
		assertEquals(Set.of(), new JsonPluginSettings(file).keys());
	}

	@Test
	public void wrongShapeIsEmptyNotAnError() throws Exception {
		JsonPluginSettings s = new JsonPluginSettings(tmp.getRoot().toPath().resolve("settings.json"));
		s.put("endpoint", "just a string");
		assertEquals(Optional.empty(), s.getObject("endpoint", Endpoint.class));
	}

	@Test
	public void unreadableFileIsSetAside() throws Exception {
		Path file = tmp.getRoot().toPath().resolve("settings.json");
		Files.writeString(file, "{not json");
		JsonPluginSettings s = new JsonPluginSettings(file);
		assertEquals(Optional.empty(), s.get("a"));
		assertTrue(Files.exists(file.resolveSibling("settings.json.bad")));
		assertFalse(Files.exists(file));
		s.put("a", "1");
		assertEquals(Optional.of("1"), new JsonPluginSettings(file).get("a"));
	}
}
