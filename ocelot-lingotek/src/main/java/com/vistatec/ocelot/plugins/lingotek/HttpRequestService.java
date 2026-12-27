package com.vistatec.ocelot.plugins.lingotek;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * Sends HTTP requests with the JDK's HTTP client. It uses the default proxy
 * selector, so the standard proxy system properties apply, and follows
 * redirects except from https to http.
 */
public class HttpRequestService implements IHttpRequestService {

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(30);

	private final HttpClient client = HttpClient.newBuilder()
			.connectTimeout(CONNECT_TIMEOUT)
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();

	@Override
	public Response executeGetRequest(String url, Map<String, String> headerParams) throws IOException {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).GET();
		if (headerParams != null) {
			headerParams.forEach(request::header);
		}
		try {
			HttpResponse<InputStream> response = client.send(request.build(),
					HttpResponse.BodyHandlers.ofInputStream());
			return new Response(response.statusCode(), response.body());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			InterruptedIOException ioe = new InterruptedIOException("Interrupted while waiting for " + url);
			ioe.initCause(e);
			throw ioe;
		}
	}
}
