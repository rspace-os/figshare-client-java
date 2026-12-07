package com.researchspace.figshare.impl;

import static org.springframework.http.HttpStatus.NO_CONTENT;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.researchspace.figshare.api.Figshare;
import com.researchspace.figshare.api.FileOperations;
import com.researchspace.figshare.model.Account;
import com.researchspace.figshare.model.ArticlePost;
import com.researchspace.figshare.model.ArticlePresenter;
import com.researchspace.figshare.model.FigshareCategory;
import com.researchspace.figshare.model.FigshareError;
import com.researchspace.figshare.model.FigshareLicense;
import com.researchspace.figshare.model.FigshareResponse;
import com.researchspace.figshare.model.FilePresenter;
import com.researchspace.figshare.model.Location;
import com.researchspace.figshare.model.PrivateArticle;
import com.researchspace.figshare.model.PrivateArticleLink;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

public final class FigshareTemplate implements Figshare {

	Logger log = LoggerFactory.getLogger(FigshareTemplate.class);

	/** Figshare's item type for a dataset, the type it assigns when none is given. */
	static final int DATASET_ITEM_TYPE_ID = 3;

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private String accessToken;

	private FileOperations fileOps;
	private FigshareUtils utils;

	protected RestTemplate getRestTemplate() {
		return restTemplate;
	}

	/**
	 * Set alternative RestTemplate
	 * @param restTemplate
	 */
	public void setRestTemplate(RestTemplate restTemplate) {
		this.restTemplate = restTemplate;
	}

	private RestTemplate restTemplate;
	
	/**
	 * Set  token for use e.g. in testing.
	 * 
	 * @param accessToken
	 */
	public void setAccessToken(String accessToken) {
		this.accessToken = accessToken;
	}

	public FigshareTemplate(String accessToken) {
		this.accessToken = accessToken;
		init();
	}

	protected void postConstructionConfiguration() {
		init();
	}

	private void init() {
		this.restTemplate = new RestTemplate(
				new BufferingClientHttpRequestFactory(new SimpleClientHttpRequestFactory()));
		configureRestTemplate();
		// File operations get a plain (non-buffered) RestTemplate to avoid
		// duplicating large upload payloads in memory. DefaultResponseErrorHandler
		// (the default) is used so errors throw proper Spring exceptions without
		// consuming/closing the response stream.
		RestTemplate fileRestTemplate = new RestTemplate();
		this.fileOps = new FileOperationsImpl(fileRestTemplate, accessToken);
		this.utils = new FigshareUtils();
	}

	public void setFileOps(FileOperations fileOps) {
		this.fileOps = fileOps;
	}

	@Override
	public boolean test() {
		return account().getEmail() != null;
	}

	@Override
	public Location createArticle(ArticlePost article) {
		String url = utils.createPath("/account/items");
		String json = marshalObject(createItemJson(article));
		HttpEntity<String> entity = utils.createJsonHttpEntity(json, accessToken);
		ResponseEntity<String> resp = getRestTemplate().postForEntity(url, entity, String.class);
		log.debug(resp.toString());
		// can't convert directly as content type of returned is text/html?
		Location location = utils.readFromString(resp, Location.class);
		return location;
	}

	@Override
	public Location createFile(Long articleId, File file) {
		String url = utils.createPath("/account/items/{articleId}/files");
		ObjectNode node = createFileJson(file);
		HttpEntity<String> entity = utils.createJsonHttpEntity(marshalObject(node), accessToken);
		ResponseEntity<String> resp = getRestTemplate().postForEntity(url, entity, String.class, articleId);
		log.debug(resp.toString());
		// can't convert directly as content type of returned is text/html?
		Location location = utils.readFromString(resp, Location.class);
		return location;
	}

	private ObjectNode createItemJson(ArticlePost article) {
		ObjectNode item = JsonNodeFactory.instance.objectNode();
		item.put("item_type_id", DATASET_ITEM_TYPE_ID);
		ObjectNode fields = item.putObject("fields");
		if (article.getTitle() != null) {
			fields.put("title", article.getTitle());
		}
		if (article.getDescription() != null) {
			fields.put("description", article.getDescription());
		}
		if (!CollectionUtils.isEmpty(article.getAuthors())) {
			fields.set("authors", MAPPER.valueToTree(article.getAuthors()));
		}
		if (!CollectionUtils.isEmpty(article.getCategories())) {
			ArrayNode categories = fields.putArray("categories");
			article.getCategories().forEach(id -> categories.addObject().put("id", id));
		}
		if (!CollectionUtils.isEmpty(article.getTags())) {
			fields.set("keywords", MAPPER.valueToTree(article.getTags()));
		}
		if (article.getLicense() != null) {
			fields.putObject("licence").put("id", article.getLicense());
		}
		if (!CollectionUtils.isEmpty(article.getRelatedMaterials())) {
			fields.set("related_materials", MAPPER.valueToTree(article.getRelatedMaterials()));
		}
		return item;
	}

	private ObjectNode createFileJson(File file) {
		JsonNodeFactory nodeFactory = new JsonNodeFactory(false);
		ObjectNode node = nodeFactory.objectNode();
		node.put("size", file.length());
		node.put("name", file.getName());
		return node;
	}

	@Override
	public Account account() {
		String url = utils.createPath("/account");
		ResponseEntity<Account> resp = getRestTemplate().exchange(url, HttpMethod.GET, createEmptyEntity(), Account.class);
		log.debug(resp.toString());
		return resp.getBody();
	}

	@Override
	public boolean deleteArticle(Long id) {
		String url = utils.createPath("/account/items/{id}");
		ResponseEntity<String> resp = getRestTemplate().exchange(url, HttpMethod.DELETE, createEmptyEntity(), String.class, id);
		log.debug(resp.toString());
		return NO_CONTENT.equals(resp.getStatusCode());
	}
	@Override
	public boolean deleteFile(Long articleId, Long fileId) {
		String url = utils.createPath("/account/items/{id}/files/{file_id}");
		ResponseEntity<String> resp = getRestTemplate().exchange(url, HttpMethod.DELETE, createEmptyEntity(), String.class, articleId, fileId);
		log.debug(resp.toString());
		return NO_CONTENT.equals(resp.getStatusCode());
	}

	private String marshalObject(Object object) {
		String json = "";
		try {
			json = MAPPER.writeValueAsString(object);
		} catch (JsonProcessingException e) {
			log.warn("JsonProcessingException on marshalling", e);
		}
		return json;
	}

	@Override
	public FileOperations getFileOperations() {
		return fileOps;
	}

	@Override
	public Location uploadFile(Long articleId, File toUpload) {
		Location newFile = createFile(articleId, toUpload);
		FilePresenter status = fileOps.getFileUploadInfo(articleId, newFile.getId());
		try {
			fileOps.uploadParts(status, toUpload);
		} catch (IOException e) {
			throw new RestClientException(
					String.format("Problem uploading file %s - %s", toUpload.getName(), e.getMessage()), e);
		}
		fileOps.markFileUploadCompleted(articleId, newFile.getId());
		return newFile;
	}
	
	@Override
	public Location dropFilesAndReplace(Long articleId, File toUpload) {
		List<FilePresenter> filesToDelete = getFiles(articleId);
		filesToDelete.stream().forEach((file)->deleteFile(articleId, file.getId()));
		return uploadFile(articleId, toUpload);
	}

	@Override
	public List<FilePresenter> getFiles(Long articleId) {
		String url = utils.createPath("/account/items/{id}/files");
		ParameterizedTypeReference<List<FilePresenter>> pt = new ParameterizedTypeReference<>() {
		};
		ResponseEntity<List<FilePresenter>> resp = getRestTemplate().exchange(url, HttpMethod.GET, createEmptyEntity(), pt,
				articleId);
		return resp.getBody();
	}

	@Override
	public ArticlePresenter getArticle(Long articleId) {
		String url = utils.createPath("/account/items/{id}");
		ResponseEntity<ArticlePresenter> resp = getRestTemplate().exchange(url, HttpMethod.GET, createEmptyEntity(),
				ArticlePresenter.class, articleId);
		log.debug(resp.getBody().toString());
		return resp.getBody();
	}
	
	protected void configureRestTemplate() {
		restTemplate.setErrorHandler(new LoggingResponseErrorHandler());
	}

	protected ByteArrayHttpMessageConverter getByteArrayMessageConverter() {
		ByteArrayHttpMessageConverter converter = new ByteArrayHttpMessageConverter();
		converter.setSupportedMediaTypes(Arrays.asList(MediaType.ALL));
		return converter;
	}

	@Override
	public List<FigshareCategory> getCategories(boolean useAccountCategories) {
		String url = utils.createPath("/categories");
		// Flag here is used to retrieve private categories for this account if set, see here: https://docs.figshare.com/#private_categories_list
		if(useAccountCategories) {
			url = utils.createPath("/account/categories");
		}

		ParameterizedTypeReference<List<FigshareCategory>> pt = new ParameterizedTypeReference<>() {
    };
		ResponseEntity<List<FigshareCategory>> resp = getRestTemplate().exchange(url, HttpMethod.GET, createEmptyEntity(), pt);
		List<FigshareCategory> cats = resp.getBody();
		return cats;
	}
	
	@Override
	public List<FigshareLicense> getLicenses(boolean useAccountLicenses) {
		String url = utils.createPath("/licences");
		// Flag here is used to retrieve private licenses for this account if set, see here: https://docs.figshare.com/#private_licenses_list
		if(useAccountLicenses) {
			url = utils.createPath("/account/licences");
		}
		ParameterizedTypeReference<List<FigshareLicense>> pt = new ParameterizedTypeReference<>() {
    };
		ResponseEntity<List<FigshareLicense>> resp = getRestTemplate().exchange(url, HttpMethod.GET, createEmptyEntity(), pt);
		List<FigshareLicense> licenses = resp.getBody();
		//set default license which is CC-BY as of Feb 2017
		licenses.stream().filter((l)->l.getUrl().toString().equals(DEFAULT_LICENSE_URL))
		                 .findFirst().ifPresent(l -> l.setDefaultLicense(true));
		    
		return licenses;
	}

	@Override
	public FigshareResponse<Location> publishArticle(Long id) {
		String url = utils.createPath("/account/items/{id}/publish");
		try {
			ResponseEntity<String> resp = getRestTemplate().postForEntity(url, createEmptyEntity(), String.class, id);
			return new FigshareResponse<>(utils.readFromString(resp, Location.class), null);
		} catch (HttpClientErrorException e) {
			// a bad token is not a publishing problem with the item, so it is thrown like everywhere else
			if (e.getStatusCode().isSameCodeAs(HttpStatus.UNAUTHORIZED)
					|| e.getStatusCode().isSameCodeAs(HttpStatus.FORBIDDEN)) {
				throw e;
			}
			FigshareError error = new FigshareError();
			error.setMessage(e.getMessage());
			error.setCode(figshareCode(e.getResponseBodyAsByteArray()));
			error.setStatus(e.getStatusCode());
			return new FigshareResponse<>(null, error);
		}
	}

	private static String figshareCode(byte[] body) {
		try {
			JsonNode code = MAPPER.readTree(body).path("code");
			return code.isMissingNode() || code.isNull() ? null : code.asText();
		} catch (IOException e) {
			return null;
		}
	}

	@Override
	public PrivateArticleLink createPrivateArticleLink(Long articleId) {
		String url = utils.createPath("/account/items/{id}/private_links");
		ResponseEntity<String> resp = getRestTemplate().postForEntity(url, createEmptyEntity(), String.class, articleId);
		PrivateArticleLink location = utils.readFromString(resp, PrivateArticleLink.class);
		log.debug(resp.getBody().toString());
		return location;
	}

	@Override
	public List<PrivateArticle> getPrivateArticleLinks(Long articleId) {
		String url = utils.createPath("/account/items/{id}/private_links");
		ParameterizedTypeReference<List<PrivateArticle>> pt = new ParameterizedTypeReference<>() {
    };
		ResponseEntity<List<PrivateArticle>> resp = getRestTemplate().exchange(url, HttpMethod.GET, createEmptyEntity(), pt, articleId);
		log.debug(resp.getBody().toString());
		return resp.getBody();
	}
	
	@Override
	public void deletePrivateArticleLink(Long articleId, String uniqueLinkKey) {
		String url = utils.createPath("/account/items/{id}/private_links/{private_link_id}");
		ResponseEntity<String> resp = getRestTemplate().exchange(url,
				HttpMethod.DELETE, createEmptyEntity(), String.class, articleId, uniqueLinkKey);
		log.debug(resp.getStatusCode().toString());
	}

	// personal token used for testing and is added to the Authorisation Header.
	private HttpEntity<String> createEmptyEntity() {
		HttpEntity<String> entity = utils.createHttpEntity("", accessToken);
		return entity;
	}

}
