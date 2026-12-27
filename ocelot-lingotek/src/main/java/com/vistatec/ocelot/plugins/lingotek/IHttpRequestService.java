package com.vistatec.ocelot.plugins.lingotek;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

public interface IHttpRequestService {

	/**
	 * Executes an HTTP GET request.
	 *
	 * @param url
	 *            the request URL
	 * @param headerParams
	 *            the request headers, or null for none
	 * @return the response, whose body the caller must close
	 * @throws IOException
	 *             if the request could not be sent or answered
	 * @throws IllegalArgumentException
	 *             if the URL isn't a valid http(s) URL
	 */
	Response executeGetRequest(String url, Map<String, String> headerParams) throws IOException;

	/** A response: its status code, and its body as a stream. */
	record Response(int statusCode, InputStream body) implements Closeable {

		/** Whether the status code is 200 (OK). */
		public boolean isSuccessful() {
			return statusCode == 200;
		}

		@Override
		public void close() throws IOException {
			body.close();
		}
	}
}
