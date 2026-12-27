package com.vistatec.ocelot.jsonld;

/** The JSON-LD could not be read: bad JSON, or a feature {@link JsonLd} does not support. */
public class JsonLdException extends Exception {
	private static final long serialVersionUID = 1L;

	public JsonLdException(String message) {
		super(message);
	}

	public JsonLdException(String message, Throwable cause) {
		super(message, cause);
	}
}
