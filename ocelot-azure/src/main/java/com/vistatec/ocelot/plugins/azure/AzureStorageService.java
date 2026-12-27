package com.vistatec.ocelot.plugins.azure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.azure.core.http.HttpClient;
import com.azure.core.http.jdk.httpclient.JdkHttpClientBuilder;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobClientBuilder;
import com.azure.storage.blob.BlobUrlParts;
import com.azure.storage.common.policy.RequestRetryOptions;
import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;
import com.azure.storage.queue.QueueMessageEncoding;
import com.azure.storage.queue.models.PeekedMessageItem;

/**
 * Blob and queue storage through the Azure SDK, authorized by a SAS token.
 * Failures are logged and reported as {@code false}. The SAS token is never
 * logged.
 *
 * @author KatiaI
 */
public class AzureStorageService implements StorageService {

	/** The JDK's HTTP client, shared by every request. */
	private static final HttpClient HTTP_CLIENT = new JdkHttpClientBuilder().build();

	/**
	 * How queue messages are encoded. The legacy SDK (v8) that Ocelot used
	 * before Base64-encoded them by default, and the current one doesn't, so
	 * this keeps messages the same for whatever reads the queue.
	 */
	static final QueueMessageEncoding MESSAGE_ENCODING = QueueMessageEncoding.BASE64;

	private final Logger logger = LoggerFactory.getLogger(getClass());

	private final String sas, blobEndpoint, queueEndpoint;

	private final RequestRetryOptions retryOptions;

	public AzureStorageService(String sas, String blobEndpoint, String queueEndpoint) {
		this(sas, blobEndpoint, queueEndpoint, new RequestRetryOptions());
	}

	AzureStorageService(String sas, String blobEndpoint, String queueEndpoint, RequestRetryOptions retryOptions) {
		this.sas = sas;
		this.blobEndpoint = blobEndpoint;
		this.queueEndpoint = queueEndpoint;
		this.retryOptions = retryOptions;
	}

	/**
	 * Uploads a file as the blob {@code <prefix>/<fileId>/<fileName>} under the
	 * blob endpoint (a container URL, possibly with a path in it), replacing
	 * any blob of that name.
	 *
	 * @return true if the upload worked
	 */
	@Override
	public boolean uploadFileToBlobStorage(String filePath, String prefix, String fileId, String fileName) {
		if (sas == null || blobEndpoint == null) {
			logger.error("No configuration parameters to handle Storage task");
			return false;
		}
		String blobUrl = null;
		try {
			BlobClient blob = blobClient(prefix + "/" + fileId + "/" + fileName);
			blobUrl = blob.getBlobUrl();
			blob.uploadFromFile(filePath, true);
			logger.info("Uploaded {} to {}", filePath, blobUrl);
			return true;
		} catch (RuntimeException e) {
			logger.error("Couldn't upload {} to {}", filePath, blobUrl != null ? blobUrl : blobEndpoint, e);
			return false;
		}
	}

	/**
	 * A client for a blob under the blob endpoint: a container URL, whose path
	 * after the container (if any) is put before the name.
	 */
	BlobClient blobClient(String name) {
		BlobUrlParts parts = BlobUrlParts.parse(blobEndpoint);
		String base = parts.getBlobName();
		String container = parts.setBlobName(null).toUrl().toString();
		return new BlobClientBuilder()
				.endpoint(container)
				.blobName(base == null || base.isEmpty() ? name : base + "/" + name)
				.sasToken(sas)
				.httpClient(HTTP_CLIENT)
				.retryOptions(retryOptions)
				.buildClient();
	}

	/**
	 * Adds a message to the queue, creating the queue if needed.
	 *
	 * @return true if the message was sent
	 */
	@Override
	public boolean sendMessageToPostUploadQueue(String message) {
		if (sas == null || queueEndpoint == null) {
			logger.error("No configuration parameters to handle Storage task");
			return false;
		}
		try {
			QueueClient queue = queue();
			queue.sendMessage(message);
			logger.info("Sent a message to {}", queueEndpoint);
			return true;
		} catch (RuntimeException e) {
			logger.error("Couldn't send a message to {}", queueEndpoint, e);
			return false;
		}
	}

	/**
	 * Logs the first message in the queue, without removing it.
	 *
	 * @return true if no errors occur
	 */
	@Override
	public boolean pickMessageFromPostUploadQueue() {
		if (sas == null || queueEndpoint == null) {
			logger.error("No configuration parameters to handle Storage task");
			return false;
		}
		try {
			PeekedMessageItem peeked = queue().peekMessage();
			if (peeked != null) {
				logger.info(peeked.getBody().toString());
			} else {
				logger.info("no message found.");
			}
			return true;
		} catch (RuntimeException e) {
			logger.error("Couldn't read a message from {}", queueEndpoint, e);
			return false;
		}
	}

	private QueueClient queue() {
		QueueClient queue = new QueueClientBuilder()
				.endpoint(queueEndpoint)
				.sasToken(sas)
				.messageEncoding(MESSAGE_ENCODING)
				.httpClient(HTTP_CLIENT)
				.retryOptions(retryOptions)
				.buildClient();
		queue.createIfNotExists();
		return queue;
	}
}
