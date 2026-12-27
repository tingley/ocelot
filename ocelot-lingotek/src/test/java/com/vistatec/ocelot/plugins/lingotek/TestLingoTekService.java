package com.vistatec.ocelot.plugins.lingotek;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.StringWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

public class TestLingoTekService {

	// .invalid is reserved and never resolves (RFC 6761), so the "wrong host"
	// test gets a real resolution failure.
	private final String baseUrl = "https://testhost.invalid";
	private final String lgTkApiKey = "testapi=testapi---";
	private final String documentID = "documentId";
	private final String langCode = "it-IT";

	private HttpServer server;

	@After
	public void stopServer() {
		if (server != null) {
			server.stop(0);
		}
	}

	private static String message(LingoTekService service, String documentID, String langCode) {
		return assertThrows(LingoTekServiceException.class, () -> service.downloadFile(documentID, langCode))
				.getMessage();
	}

	@Test
	public void getRequestTest() throws Exception {
		StringWriter writer = new StringWriter();
		LingoTekService service = new LingoTekService(baseUrl, lgTkApiKey, new TestOKHttpRequestService(writer));
		File file = service.downloadFile(documentID, langCode);
		file.deleteOnExit();
		String expectedUrl = baseUrl + "/api/document/" + documentID + "/content?locale_code=" + langCode;
		String headers = "Accept=application/x-xliff+xml" + TestOKHttpRequestService.DATA_SEPARATOR
				+ "Authorization=Bearer " + lgTkApiKey;
		assertEquals(expectedUrl + TestOKHttpRequestService.DATA_SEPARATOR + headers, writer.toString());
		assertEquals("File from LingoTek", Files.readString(file.toPath()));
	}

	@Test
	public void getRequestWrongHostTest() {
		LingoTekService service = new LingoTekService(baseUrl, lgTkApiKey);
		assertEquals("The LingoTek host could be wrong. Please, check the configuration and try again.",
				message(service, documentID, langCode));
	}

	@Test
	public void getRequestInvalidUrlTest() {
		LingoTekService service = new LingoTekService("not a url", lgTkApiKey);
		assertEquals("The LingoTek URL isn't valid. Please check the configuration and try again.",
				message(service, documentID, langCode));
	}

	@Test
	public void getRequestNotFoundTest() {
		LingoTekService service = new LingoTekService(baseUrl, lgTkApiKey, new StatusHttpService(404));
		assertEquals("Document not found. Please check the document ID and try again",
				message(service, documentID, langCode));
	}

	@Test
	public void getRequestUnauthorizedTest() {
		LingoTekService service = new LingoTekService(baseUrl, lgTkApiKey, new StatusHttpService(401));
		assertEquals(0, message(service, documentID, langCode).indexOf("Unauthorized to access the LingoTek server"));
	}

	@Test
	public void getRequestGenericErrorTest() {
		LingoTekService service = new LingoTekService(baseUrl, lgTkApiKey, new StatusHttpService(400));
		assertEquals(0, message(service, documentID, langCode).indexOf("Error response received from the LingoTek server"));
	}

	/** The real HTTP client, against a server on the loopback interface. */
	private String startServer(int status, String body, AtomicReference<String> request) throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", exchange -> {
			request.set(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " Accept="
					+ exchange.getRequestHeaders().getFirst("Accept") + " Authorization="
					+ exchange.getRequestHeaders().getFirst("Authorization"));
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(status, bytes.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(bytes);
			}
		});
		server.start();
		return "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
	}

	@Test
	public void downloadsWithTheJdkClient() throws Exception {
		AtomicReference<String> request = new AtomicReference<>();
		String url = startServer(200, "<xliff version=\"1.2\"/>", request);
		File file = new LingoTekService(url, lgTkApiKey).downloadFile(documentID, langCode);
		file.deleteOnExit();
		assertEquals("<xliff version=\"1.2\"/>", Files.readString(file.toPath()));
		assertEquals("GET /api/document/documentId/content?locale_code=it-IT Accept=application/x-xliff+xml"
				+ " Authorization=Bearer " + lgTkApiKey, request.get());
	}

	@Test
	public void reportsStatusesFromTheJdkClient() throws Exception {
		String url = startServer(404, "missing", new AtomicReference<>());
		assertEquals("Document not found. Please check the document ID and try again",
				message(new LingoTekService(url, lgTkApiKey), documentID, langCode));
	}
}

class TestOKHttpRequestService implements IHttpRequestService {

	private final StringWriter writer;

	public static final String DATA_SEPARATOR = "|";

	public TestOKHttpRequestService(StringWriter writer) {
		this.writer = writer;
	}

	@Override
	public Response executeGetRequest(String url, Map<String, String> headerParams) {
		writer.append(url);
		if (headerParams != null) {
			for (Entry<String, String> param : new TreeMap<>(headerParams).entrySet()) {
				writer.append(DATA_SEPARATOR).append(param.getKey()).append("=").append(param.getValue());
			}
		}
		return new Response(200, new ByteArrayInputStream("File from LingoTek".getBytes(StandardCharsets.UTF_8)));
	}
}

class StatusHttpService implements IHttpRequestService {

	private final int status;

	StatusHttpService(int status) {
		this.status = status;
	}

	@Override
	public Response executeGetRequest(String url, Map<String, String> headerParams) {
		return new Response(status, new ByteArrayInputStream(new byte[0]));
	}
}
