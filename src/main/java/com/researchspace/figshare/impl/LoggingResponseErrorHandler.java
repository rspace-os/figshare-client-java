package com.researchspace.figshare.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

/**
 * Logs every error response, then throws an {@link HttpClientErrorException} (4xx) or
 * {@link HttpServerErrorException} (5xx) whose message is Figshare's own {@code message}, or
 * {@code "<status code> <status text>"} when the body has none.
 *
 * @author rspace
 */
@Slf4j
public class LoggingResponseErrorHandler extends DefaultResponseErrorHandler {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	@Override
	public void handleError(ClientHttpResponse response) throws IOException {
		HttpStatusCode status = response.getStatusCode();
		String statusText = response.getStatusText();
		log.error("Response error: {} {}", status, statusText);
		// the body stream can be read only once, so the exception is built from these bytes
		byte[] bodyBytes = response.getBody().readAllBytes();
		log.error(new String(bodyBytes, StandardCharsets.UTF_8));
		String message = figshareMessage(bodyBytes);
		if (message == null) {
			message = status.value() + " " + statusText;
		}
		if (status.is4xxClientError()) {
			throw HttpClientErrorException.create(message, status, statusText,
					response.getHeaders(), bodyBytes, StandardCharsets.UTF_8);
		}
		throw HttpServerErrorException.create(message, status, statusText,
				response.getHeaders(), bodyBytes, StandardCharsets.UTF_8);
	}

	private static String figshareMessage(byte[] body) {
		try {
			JsonNode message = MAPPER.readTree(body).path("message");
			return message.isTextual() && !message.asText().isBlank() ? message.asText() : null;
		} catch (IOException e) {
			return null;
		}
	}

}
