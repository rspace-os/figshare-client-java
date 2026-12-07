package com.researchspace.figshare.model;

import static org.junit.Assert.*;

import java.net.MalformedURLException;
import java.net.URL;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

public class PrivateArticleLinkTest {

	private static final String EXPECTED_WEB_URL = "https://figshare.com/s/12345";

	@Before
	public void setUp() throws Exception {
	}

	@After
	public void tearDown() throws Exception {
	}

	@Test
	public void testGetWeblink() throws MalformedURLException {	
		PrivateArticleLink link = new PrivateArticleLink(new URL("http://figshare/someid/12345"), null);
		assertEquals(EXPECTED_WEB_URL, link.getWeblink().toString());	
	}

	@Test
	public void weblinkPrefersHtmlLocation() throws Exception {
		PrivateArticleLink link = new ObjectMapper().readValue(
				"{\"location\": \"https://api.figshare.com/v3/account/items/1/private_links/999\","
				+ " \"html_location\": \"https://figshare.com/s/d5ec7a85bcd6dbe9d9b2\","
				+ " \"token\": \"d5ec7a85bcd6dbe9d9b2\"}", PrivateArticleLink.class);

		assertEquals("https://figshare.com/s/d5ec7a85bcd6dbe9d9b2", link.getWeblink().toString());
	}

}
