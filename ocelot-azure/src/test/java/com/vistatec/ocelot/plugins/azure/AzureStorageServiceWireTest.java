package com.vistatec.ocelot.plugins.azure;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.azure.storage.common.policy.RequestRetryOptions;
import com.azure.storage.common.policy.RetryPolicyType;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * The storage service against a local server that answers like Azure
 * Storage, to check what is sent. Local endpoints use the path-style URLs of
 * the storage emulator: {@code http://host:port/<account>/<container>}.
 */
public class AzureStorageServiceWireTest {

	private static final String SAS = "sv=2022-11-02&ss=bq&sig=c2VjcmV0";
	private static final String DATE = "Mon, 01 Jan 2024 00:00:00 GMT";

	/** A request, with its path decoded, as the service reads it. */
	private record Request(String method, String path, String query, String blobType, byte[] body) {
	}

	private HttpServer server;
	private String base;
	private final List<Request> requests = new ArrayList<>();
	/** The body of the next peek response's message, as stored (encoded). */
	private String storedMessageText = "";

	@Before
	public void startServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", this::handle);
		server.start();
		base = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort() + "/devaccount";
	}

	@After
	public void stopServer() {
		server.stop(0);
	}

	private void handle(HttpExchange exchange) throws IOException {
		byte[] body = exchange.getRequestBody().readAllBytes();
		String path = exchange.getRequestURI().getPath();
		String query = exchange.getRequestURI().getRawQuery();
		synchronized (requests) {
			requests.add(new Request(exchange.getRequestMethod(), path, query,
					exchange.getRequestHeaders().getFirst("x-ms-blob-type"), body));
		}
		String method = exchange.getRequestMethod();
		if (method.equals("POST") && path.endsWith("/messages")) {
			respond(exchange, 201, "<?xml version=\"1.0\" encoding=\"utf-8\"?><QueueMessagesList><QueueMessage>"
					+ "<MessageId>m1</MessageId><InsertionTime>" + DATE + "</InsertionTime><ExpirationTime>" + DATE
					+ "</ExpirationTime><PopReceipt>p1</PopReceipt><TimeNextVisible>" + DATE
					+ "</TimeNextVisible></QueueMessage></QueueMessagesList>");
		} else if (method.equals("GET") && path.endsWith("/messages")) {
			respond(exchange, 200, "<?xml version=\"1.0\" encoding=\"utf-8\"?><QueueMessagesList><QueueMessage>"
					+ "<MessageId>m1</MessageId><InsertionTime>" + DATE + "</InsertionTime><ExpirationTime>" + DATE
					+ "</ExpirationTime><DequeueCount>0</DequeueCount><MessageText>" + storedMessageText
					+ "</MessageText></QueueMessage></QueueMessagesList>");
		} else if (method.equals("PUT")) {
			// Put Blob, or Create Queue.
			exchange.getResponseHeaders().add("ETag", "\"0x1\"");
			exchange.getResponseHeaders().add("Last-Modified", DATE);
			respond(exchange, 201, "");
		} else {
			respond(exchange, 400, "");
		}
	}

	private static void respond(HttpExchange exchange, int status, String body) throws IOException {
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		if (!body.isEmpty()) {
			exchange.getResponseHeaders().add("Content-Type", "application/xml");
		}
		exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
		try (OutputStream out = exchange.getResponseBody()) {
			out.write(bytes);
		}
	}

	private static RequestRetryOptions noRetries() {
		return new RequestRetryOptions(RetryPolicyType.FIXED, 1, (Integer) null, null, null, null);
	}

	private AzureStorageService service() {
		return new AzureStorageService(SAS, base + "/xliff", base + "/postupload", noRetries());
	}

	@Test
	public void uploadsTheFileAsABlockBlob() throws Exception {
		Path file = Files.createTempFile("azure", ".xlf");
		file.toFile().deleteOnExit();
		Files.writeString(file, "<xliff version=\"1.2\"/>");

		assertTrue(service().uploadFileToBlobStorage(file.toString(), "unprocessed", "id-1", "my file.xlf"));

		assertEquals(1, requests.size());
		Request put = requests.get(0);
		assertEquals("PUT", put.method());
		// The SDK sends the "/"s in a blob name as %2F, which the service decodes.
		assertEquals("/devaccount/xliff/unprocessed/id-1/my file.xlf", put.path());
		assertTrue(put.query(), put.query().contains("sig=c2VjcmV0"));
		assertEquals("BlockBlob", put.blobType());
		assertArrayEquals(Files.readAllBytes(file), put.body());
	}

	@Test
	public void sendsBase64MessagesAsTheLegacySdkDid() {
		String json = "{\"fileId\":\"id-1\",\"name\":\"caf\u00e9\"}";
		assertTrue(service().sendMessageToPostUploadQueue(json));

		assertEquals(2, requests.size());
		assertEquals("PUT /devaccount/postupload", requests.get(0).method() + " " + requests.get(0).path());
		Request post = requests.get(1);
		assertEquals("POST /devaccount/postupload/messages", post.method() + " " + post.path());
		String expected = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
		String body = new String(post.body(), StandardCharsets.UTF_8);
		assertTrue(body, body.contains("<MessageText>" + expected + "</MessageText>"));
	}

	@Test
	public void peeksAMessage() {
		storedMessageText = Base64.getEncoder().encodeToString("{}".getBytes(StandardCharsets.UTF_8));
		assertTrue(service().pickMessageFromPostUploadQueue());
		assertEquals("GET", requests.get(requests.size() - 1).method());
		assertTrue(requests.get(requests.size() - 1).query().contains("peekonly=true"));
	}

	@Test
	public void failuresAreReportedNotThrown() throws Exception {
		Path file = Files.createTempFile("azure", ".xlf");
		file.toFile().deleteOnExit();
		// .invalid never resolves (RFC 6761).
		AzureStorageService unreachable = new AzureStorageService(SAS, "https://account.blob.core.invalid/xliff",
				"https://account.queue.core.invalid/postupload", noRetries());
		assertFalse(unreachable.uploadFileToBlobStorage(file.toString(), "unprocessed", "id", "a.xlf"));
		assertFalse(unreachable.sendMessageToPostUploadQueue("{}"));
		assertFalse(service().uploadFileToBlobStorage("/no/such/file.xlf", "unprocessed", "id", "a.xlf"));
		AzureStorageService badUrl = new AzureStorageService(SAS, "not a url", "not a url", noRetries());
		assertFalse(badUrl.uploadFileToBlobStorage(file.toString(), "unprocessed", "id", "a.xlf"));
		assertFalse(badUrl.sendMessageToPostUploadQueue("{}"));
	}

	@Test
	public void blobNamesGoUnderTheEndpointsPath() {
		AzureStorageService s = new AzureStorageService(SAS,
				"https://account.blob.core.windows.net/xliff/incoming", null);
		String url = s.blobClient("unprocessed/id/my file.xlf").getBlobUrl();
		assertEquals("account.blob.core.windows.net", URI.create(url).getHost());
		assertEquals("/xliff/incoming/unprocessed/id/my file.xlf", URI.create(url).getPath());
	}
}
