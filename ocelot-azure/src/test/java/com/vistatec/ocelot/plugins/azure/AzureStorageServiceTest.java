package com.vistatec.ocelot.plugins.azure;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.nio.file.Paths;
import java.util.UUID;

import org.junit.Before;
import org.junit.Test;

/**
 * Talks to a real Azure Storage account, so it is skipped unless one is given:
 * {@code -Docelot.azure.sas=... -Docelot.azure.blob=... -Docelot.azure.queue=...}
 * (messages go to the queue name with "-test" appended).
 */
public class AzureStorageServiceTest {
	private AzureStorageService storageService;
	private String jsonMessage;
	private String xlfFilePath;
	private final String fileName = "azure_test_file.xlf";
	private String fileId;

	@Before
	public void setUp() throws Exception {
		AzureSettings s = new AzureSettings(System.getProperty("ocelot.azure.sas"),
				System.getProperty("ocelot.azure.blob"), System.getProperty("ocelot.azure.queue"));
		assumeTrue("No Azure account configured", s.configured());
		storageService = new AzureStorageService(s.sas(), s.blobEndpoint(), s.queueEndpoint() + "-test");
		fileId = UUID.randomUUID().toString();
		jsonMessage = Util.serializeToJson(Util.getPostUploadRequest(fileId));
		xlfFilePath = Paths.get(getClass().getClassLoader().getResource(fileName).toURI()).toString();
	}

	@Test
	public void testUploadFileToBlobStorage() {
		assertTrue(storageService.uploadFileToBlobStorage(xlfFilePath, "unit-tests", fileId, fileName));
	}

	@Test
	public void testSendMessageToPostUploadQueue() {
		assertTrue(storageService.sendMessageToPostUploadQueue(jsonMessage));
	}

	@Test
	public void testPickMessageFromPostUploadQueue() {
		assertTrue(storageService.pickMessageFromPostUploadQueue());
	}
}
