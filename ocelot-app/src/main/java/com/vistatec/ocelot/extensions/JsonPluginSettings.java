package com.vistatec.ocelot.extensions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.vistatec.ocelot.plugin.api.PluginSettings;

/**
 * A plugin's settings, kept as one JSON object in a file and saved after every
 * change.
 */
class JsonPluginSettings implements PluginSettings {
	private static final Logger LOG = LoggerFactory.getLogger(JsonPluginSettings.class);
	private static final ObjectMapper MAPPER = new ObjectMapper()
			.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
			.enable(SerializationFeature.INDENT_OUTPUT);

	private final Path file;
	private ObjectNode values;

	JsonPluginSettings(Path file) {
		this.file = file;
	}

	private ObjectNode values() {
		if (values == null) {
			values = MAPPER.createObjectNode();
			if (Files.exists(file)) {
				try {
					JsonNode node = MAPPER.readTree(file.toFile());
					if (node instanceof ObjectNode) {
						values = (ObjectNode) node;
					} else {
						throw new IOException("not a JSON object");
					}
				} catch (IOException e) {
					Path bad = file.resolveSibling(file.getFileName() + ".bad");
					LOG.warn("Unreadable plugin settings in " + file + ", moved to " + bad, e);
					try {
						Files.move(file, bad, StandardCopyOption.REPLACE_EXISTING);
					} catch (IOException e2) {
						LOG.warn("Could not move " + file, e2);
					}
				}
			}
		}
		return values;
	}

	private void save() {
		try {
			Files.createDirectories(file.getParent());
			Path tmp = Files.createTempFile(file.getParent(), "settings", ".tmp");
			MAPPER.writeValue(tmp.toFile(), values);
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			// The API promises immediate saves, but a failure shouldn't lose the
			// in-memory value for this session.
			LOG.error("Could not save plugin settings to " + file, e);
		}
	}

	@Override
	public synchronized Optional<String> get(String key) {
		JsonNode n = values().get(key);
		if (n == null || n.isNull()) {
			return Optional.empty();
		}
		return Optional.of(n.isTextual() ? n.textValue() : n.toString());
	}

	@Override
	public synchronized void put(String key, String value) {
		if (value == null) {
			remove(key);
			return;
		}
		values().put(key, value);
		save();
	}

	@Override
	public synchronized void remove(String key) {
		if (values().remove(key) != null) {
			save();
		}
	}

	@Override
	public synchronized Set<String> keys() {
		Set<String> keys = new LinkedHashSet<>();
		values().fieldNames().forEachRemaining(keys::add);
		return keys;
	}

	@Override
	public synchronized <T> Optional<T> getObject(String key, Class<T> type) {
		JsonNode n = values().get(key);
		if (n == null || n.isNull()) {
			return Optional.empty();
		}
		try {
			return Optional.ofNullable(MAPPER.treeToValue(n, type));
		} catch (JsonProcessingException | IllegalArgumentException e) {
			LOG.warn("Plugin setting '" + key + "' in " + file + " doesn't fit " + type.getName(), e);
			return Optional.empty();
		}
	}

	@Override
	public synchronized void putObject(String key, Object value) {
		if (value == null) {
			remove(key);
			return;
		}
		values().set(key, MAPPER.valueToTree(value));
		save();
	}
}
