package com.researchspace.figshare.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.researchspace.figshare.model.ArticlePost;
import com.researchspace.figshare.model.ArticlePresenter;
import com.researchspace.figshare.model.Author;
import com.researchspace.figshare.model.FigshareLicense;
import com.researchspace.figshare.model.FigshareResponse;
import com.researchspace.figshare.model.Location;
import com.researchspace.figshare.model.RelatedMaterial;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestMatcher;
import org.springframework.test.web.client.response.DefaultResponseCreator;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Unit tests for FigshareTemplate using MockRestServiceServer.
 *
 * These tests reproduce the RSDEV-1081 bug: POST requests to the Figshare API
 * were missing the Content-Type: application/json header. Combined with a
 * LoggingResponseErrorHandler that closed the response body stream, this caused
 * "java.io.IOException: stream is closed" when the server rejected the request.
 */
public class FigshareTemplateTest {

    private static final String TEST_TOKEN = "test-token";
    private static final String BASE_URL = "https://api.figshare.com/v3";
    private static final String ARTICLE_URL = BASE_URL + "/account/items";
    private static final long ARTICLE_ID = 12345L;
    private static final long FILE_ID = 67890L;

    private static final String PLAN_DOI = "10.12345/plan.678";

    private FigshareTemplate figshareTemplate;
    private MockRestServiceServer mockServer;

    @Before
    public void setUp() {
        figshareTemplate = new FigshareTemplate(TEST_TOKEN);
        mockServer = MockRestServiceServer.createServer(figshareTemplate.getRestTemplate());
    }

    /**
     * Reproduces the core bug from RSDEV-1081: createArticle must send
     * Content-Type: application/json so the Figshare API accepts the request.
     * Before the fix this test failed because the header was missing.
     */
    @Test
    public void testCreateArticle_sendsContentTypeApplicationJson() {
        mockServer.expect(requestTo(ARTICLE_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"location\": \"" + ARTICLE_URL + "/" + ARTICLE_ID + "\"}"));

        ArticlePost article = ArticlePost.builder().title("Test article").description("Description").build();
        Location location = figshareTemplate.createArticle(article);

        assertNotNull(location);
        assertEquals(Long.valueOf(ARTICLE_ID), location.getId());
        mockServer.verify();
    }

    private void expectCreateFails(HttpStatus status, MediaType contentType, String body) {
        mockServer.expect(requestTo(ARTICLE_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(status).contentType(contentType).body(body));
    }

    @Test
    public void testCreateArticle_clientErrorThrowsWithFigshareMessage() {
        expectCreateFails(HttpStatus.UNPROCESSABLE_ENTITY, MediaType.APPLICATION_JSON,
                "{\"message\": \"Invalid params: tags (Unknown field name(s))\", \"code\": \"InvalidParams\"}");

        HttpClientErrorException e = assertThrows(HttpClientErrorException.class,
                () -> figshareTemplate.createArticle(ArticlePost.builder().title("Test").build()));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, e.getStatusCode());
        assertEquals("Invalid params: tags (Unknown field name(s))", e.getMessage());
        mockServer.verify();
    }

    @Test
    public void testCreateArticle_serverErrorThrowsWithFigshareMessage() {
        expectCreateFails(HttpStatus.INTERNAL_SERVER_ERROR, MediaType.APPLICATION_JSON,
                "{\"message\": \"Internal Server Error\", \"code\": 500}");

        HttpServerErrorException e = assertThrows(HttpServerErrorException.class,
                () -> figshareTemplate.createArticle(ArticlePost.builder().title("Test").build()));

        assertEquals("Internal Server Error", e.getMessage());
        mockServer.verify();
    }

    @Test
    public void testCreateArticle_errorWithoutJsonMessageFallsBackToStatus() {
        expectCreateFails(HttpStatus.BAD_GATEWAY, MediaType.TEXT_HTML, "<html>Bad Gateway</html>");

        HttpServerErrorException e = assertThrows(HttpServerErrorException.class,
                () -> figshareTemplate.createArticle(ArticlePost.builder().title("Test").build()));

        assertEquals("502 Bad Gateway", e.getMessage());
        mockServer.verify();
    }

    @Test
    public void testPublishArticle_errorIsReturnedAsFigshareError() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/publish"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\": \"Missing mandatory fields\", \"code\": \"BadRequest\"}"));

        FigshareResponse<Location> response = figshareTemplate.publishArticle(ARTICLE_ID);

        assertTrue(response.hasError());
        assertEquals("Missing mandatory fields", response.getError().getMessage());
        assertEquals(HttpStatus.BAD_REQUEST, response.getError().getStatus());
        mockServer.verify();
    }

    /**
     * 403 Forbidden must propagate as an exception (bad token scenario).
     */
    @Test
    public void testCreateArticle_403ResponseThrowsException() {
        mockServer.expect(requestTo(ARTICLE_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\": \"You have reached the maximum number of allowable items\","
                                + " \"code\": \"AccountLimitsReached\"}"));

        ArticlePost article = ArticlePost.builder().title("Test").build();
        try {
            figshareTemplate.createArticle(article);
            fail("Expected HttpClientErrorException for 403 Forbidden");
        } catch (HttpClientErrorException e) {
            assertEquals(HttpStatus.FORBIDDEN, e.getStatusCode());
            assertEquals("You have reached the maximum number of allowable items", e.getMessage());
        } finally {
            mockServer.verify();
        }
    }

    /**
     * createFile must also send Content-Type: application/json — it sends a JSON
     * body describing the file metadata. Before the fix this header was missing.
     */
    @Test
    public void testCreateFile_sendsContentTypeApplicationJson() throws IOException {
        File tempFile = File.createTempFile("figshare-test", ".dat");
        tempFile.deleteOnExit();
        Files.write(tempFile.toPath(), new byte[]{1, 2, 3, 4, 5});

        String fileUrl = ARTICLE_URL + "/" + ARTICLE_ID + "/files";
        mockServer.expect(requestTo(fileUrl))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"location\": \"" + ARTICLE_URL + "/" + ARTICLE_ID + "/files/" + FILE_ID + "\"}"));

        Location fileLocation = figshareTemplate.createFile(ARTICLE_ID, tempFile);

        assertNotNull(fileLocation);
        assertEquals(Long.valueOf(FILE_ID), fileLocation.getId());
        mockServer.verify();
    }

    @Test
    public void testCreateArticle_sendsRelatedMaterials() {
        mockServer.expect(requestTo(ARTICLE_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonBody(body -> {
                    JsonNode relatedMaterials = body.path("fields").get("related_materials");
                    assertNotNull("related_materials missing", relatedMaterials);
                    assertEquals(1, relatedMaterials.size());
                    JsonNode material = relatedMaterials.get(0);
                    assertEquals(PLAN_DOI, material.get("identifier").asText());
                    assertEquals("DOI", material.get("identifier_type").asText());
                    assertEquals("IsDocumentedBy", material.get("relation").asText());
                    assertFalse("unset title should be left out", material.has("title"));
                }))
                .andRespond(createdArticleResponse());

        RelatedMaterial plan = RelatedMaterial.builder()
                .identifier(PLAN_DOI).identifierType("DOI").relation("IsDocumentedBy").build();
        ArticlePost article = ArticlePost.builder().title("Test").relatedMaterial(plan).build();
        figshareTemplate.createArticle(article);

        mockServer.verify();
    }

    @Test
    public void testCreateArticle_withoutRelatedMaterialsSendsNoRelatedMaterialsField() {
        mockServer.expect(requestTo(ARTICLE_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonBody(body -> assertFalse(
                        "related_materials should be left out", body.path("fields").has("related_materials"))))
                .andRespond(createdArticleResponse());

        ArticlePost article = ArticlePost.builder().title("Test").build();
        figshareTemplate.createArticle(article);

        mockServer.verify();
    }

    @Test
    public void testGetArticle_readsRelatedMaterials() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.OK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"fields\": {\"title\": \"Test\", \"related_materials\": [{"
                                + "\"id\": 10432, \"identifier\": \"" + PLAN_DOI + "\", "
                                + "\"identifier_type\": \"DOI\", \"relation\": \"IsDocumentedBy\", "
                                + "\"title\": \"Data management plan\", \"is_linkout\": false, "
                                + "\"link\": \"https://doi.org/" + PLAN_DOI + "\"}]}}"));

        ArticlePresenter article = figshareTemplate.getArticle(ARTICLE_ID);

        mockServer.verify();
        assertEquals(1, article.getFields().getRelatedMaterials().size());
        RelatedMaterial material = article.getFields().getRelatedMaterials().get(0);
        assertEquals(PLAN_DOI, material.getIdentifier());
        assertEquals("DOI", material.getIdentifierType());
        assertEquals("IsDocumentedBy", material.getRelation());
        assertEquals("Data management plan", material.getTitle());
    }

    private static RequestMatcher jsonBody(Consumer<JsonNode> assertions) {
        return request -> {
            String body = ((MockClientHttpRequest) request).getBodyAsString();
            assertions.accept(new ObjectMapper().readTree(body));
        };
    }

    private static DefaultResponseCreator createdArticleResponse() {
        return withStatus(HttpStatus.CREATED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"location\": \"" + ARTICLE_URL + "/" + ARTICLE_ID + "\"}");
    }

    @Test
    public void testGetLicenses_usesLicencesPath() {
        mockServer.expect(requestTo(BASE_URL + "/licences"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"value\": 1, \"name\": \"CC BY 4.0\","
                        + " \"url\": \"https://creativecommons.org/licenses/by/4.0/\"}]", MediaType.APPLICATION_JSON));

        List<FigshareLicense> licenses = figshareTemplate.getLicenses(false);

        assertEquals(1, licenses.size());
        assertTrue(licenses.get(0).isDefaultLicense());
        mockServer.verify();
    }

    @Test
    public void testFileOperations_useItemsPath() {
        RestTemplate fileRestTemplate = new RestTemplate();
        MockRestServiceServer fileServer = MockRestServiceServer.createServer(fileRestTemplate);
        FileOperationsImpl fileOps = new FileOperationsImpl(fileRestTemplate, TEST_TOKEN);
        String fileUrl = ARTICLE_URL + "/" + ARTICLE_ID + "/files/" + FILE_ID;
        fileServer.expect(requestTo(fileUrl)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\": " + FILE_ID + ", \"upload_url\": \"https://fup.figshare.com/upload/t\","
                        + " \"upload_token\": \"t\", \"status\": \"created\", \"name\": \"a.dat\", \"size\": 5}",
                        MediaType.APPLICATION_JSON));
        fileServer.expect(requestTo(fileUrl)).andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.ACCEPTED));

        assertEquals(Long.valueOf(FILE_ID), fileOps.getFileUploadInfo(ARTICLE_ID, FILE_ID).getId());
        assertTrue(fileOps.markFileUploadCompleted(ARTICLE_ID, FILE_ID));
        fileServer.verify();
    }

    private void expectCreate(String expectedBody) throws IOException {
        JsonNode expected = new ObjectMapper().readTree(expectedBody);
        mockServer.expect(requestTo(ARTICLE_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonBody(body -> assertEquals(expected, body)))
                .andRespond(createdArticleResponse());
    }

    @Test
    public void testCreateArticle_sendsV3ItemBody() throws IOException {
        expectCreate("{\"item_type_id\":3,\"fields\":{"
                + "\"title\":\"T\",\"description\":\"D\","
                + "\"authors\":[{\"type\":1,\"first_name\":\"Ada\",\"last_name\":\"Lovelace\"},"
                + "{\"type\":1,\"last_name\":\"Plato\"}],"
                + "\"categories\":[{\"id\":29200}],"
                + "\"keywords\":[\"RSpace\"],"
                + "\"licence\":{\"id\":1}}}");

        figshareTemplate.createArticle(ArticlePost.builder().title("T").description("D")
                .author(new Author("Ada", "Lovelace")).author(new Author(null, "Plato"))
                .category(29200L).tags(Arrays.asList("RSpace")).license(1).build());

        mockServer.verify();
    }

    @Test
    public void testCreateArticle_omitsUnsetFields() throws IOException {
        expectCreate("{\"item_type_id\":3,\"fields\":{\"title\":\"T\"}}");

        figshareTemplate.createArticle(ArticlePost.builder().title("T").build());

        mockServer.verify();
    }

    @Test
    public void testGetArticle_readsMetadataFromFields() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\": 12345, \"item_type_id\": 3,"
                        + "\"url_private_html\": \"https://figshare.com/account/articles/12345\","
                        + "\"url_public_html\": \"https://figshare.com/articles/dataset/_/12345\","
                        + "\"fields\": {\"title\": \"T\", \"description\": \"D\","
                        + "\"authors\": [{\"type\": 1, \"first_name\": \"Ada\", \"last_name\": \"Lovelace\", \"id\": 7}],"
                        + "\"categories\": [{\"id\": 29200, \"title\": \"Software testing, verification and validation\","
                        + " \"parent_id\": 29176, \"path\": \"/x\", \"source_id\": \"460\", \"taxonomy_id\": 100}],"
                        + "\"keywords\": [\"RSpace\"],"
                        + "\"licence\": {\"id\": 1, \"value\": 1, \"name\": \"CC BY 4.0\","
                        + " \"url\": \"https://creativecommons.org/licenses/by/4.0/\"}}}", MediaType.APPLICATION_JSON));

        ArticlePresenter article = figshareTemplate.getArticle(ARTICLE_ID);

        assertEquals("https://figshare.com/account/articles/12345", article.getPrivateURL().toString());
        assertEquals("D", article.getFields().getDescription());
        assertEquals("Lovelace", article.getFields().getAuthors().get(0).getLastName());
        assertEquals(Long.valueOf(29200L), article.getFields().getCategories().get(0).getId());
        assertEquals("RSpace", article.getFields().getKeywords().get(0));
        assertEquals(Integer.valueOf(1), article.getFields().getLicence().getValue());
        mockServer.verify();
    }

    @Test
    public void testPublishArticle_errorKeepsFigshareCode() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/publish"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\": \"Missing mandatory fields\", \"code\": \"BadRequest\"}"));

        FigshareResponse<Location> response = figshareTemplate.publishArticle(ARTICLE_ID);

        assertEquals("BadRequest", response.getError().getCode());
        mockServer.verify();
    }

    @Test
    public void testPublishArticle_forbiddenThrows() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/publish"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\": \"Invalid token\", \"code\": \"Forbidden\"}"));

        HttpClientErrorException e = assertThrows(HttpClientErrorException.class,
                () -> figshareTemplate.publishArticle(ARTICLE_ID));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatusCode());
        mockServer.verify();
    }

    @Test
    public void testPublishArticle_successReturnsLocation() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/publish"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"location\": \"" + BASE_URL + "/articles/" + ARTICLE_ID + "\"}"));

        FigshareResponse<Location> response = figshareTemplate.publishArticle(ARTICLE_ID);

        assertFalse(response.hasError());
        assertEquals(Long.valueOf(ARTICLE_ID), response.getData().getId());
        mockServer.verify();
    }

    @Test
    public void testPublishArticle_unauthorizedThrows() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/publish"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\": \"Token expired\", \"code\": \"Unauthorized\"}"));

        HttpClientErrorException e = assertThrows(HttpClientErrorException.class,
                () -> figshareTemplate.publishArticle(ARTICLE_ID));

        assertEquals(HttpStatus.UNAUTHORIZED, e.getStatusCode());
        mockServer.verify();
    }

    @Test
    public void testPublishArticle_nonJsonErrorFallsBackToStatus() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/publish"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.TEXT_HTML)
                        .body("<html>Bad Request</html>"));

        FigshareResponse<Location> response = figshareTemplate.publishArticle(ARTICLE_ID);

        assertEquals("400 Bad Request", response.getError().getMessage());
        assertNull(response.getError().getCode());
        assertEquals(HttpStatus.BAD_REQUEST, response.getError().getStatus());
        mockServer.verify();
    }

    @Test
    public void testPublishArticle_serverErrorThrows() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/publish"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThrows(HttpServerErrorException.class, () -> figshareTemplate.publishArticle(ARTICLE_ID));
        mockServer.verify();
    }

    @Test
    public void testDeleteArticle_notFoundWithEmptyBodyThrowsWithStatus() {
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        HttpClientErrorException e = assertThrows(HttpClientErrorException.class,
                () -> figshareTemplate.deleteArticle(ARTICLE_ID));

        assertEquals("404 Not Found", e.getMessage());
        mockServer.verify();
    }

    @Test
    public void testItemEndpoints_useV3Paths() {
        mockServer.expect(requestTo(BASE_URL + "/account/licences")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"value\": 2, \"name\": \"Mine\", \"url\": \"https://example.org/l\"}]",
                        MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/files")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/files/" + FILE_ID))
                .andExpect(method(HttpMethod.DELETE)).andRespond(withStatus(HttpStatus.NO_CONTENT));
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/private_links")).andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"location\": \"https://figshare.com/s/abc\"}"));
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/private_links")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo(ARTICLE_URL + "/" + ARTICLE_ID + "/private_links/abc"))
                .andExpect(method(HttpMethod.DELETE)).andRespond(withStatus(HttpStatus.NO_CONTENT));

        assertEquals(1, figshareTemplate.getLicenses(true).size());
        assertTrue(figshareTemplate.getFiles(ARTICLE_ID).isEmpty());
        assertTrue(figshareTemplate.deleteFile(ARTICLE_ID, FILE_ID));
        assertNotNull(figshareTemplate.createPrivateArticleLink(ARTICLE_ID));
        assertTrue(figshareTemplate.getPrivateArticleLinks(ARTICLE_ID).isEmpty());
        figshareTemplate.deletePrivateArticleLink(ARTICLE_ID, "abc");
        mockServer.verify();
    }
}
