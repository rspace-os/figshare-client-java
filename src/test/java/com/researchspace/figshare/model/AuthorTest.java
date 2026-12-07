package com.researchspace.figshare.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public class AuthorTest {

	private final ObjectMapper om = new ObjectMapper();

	@Test
	public void personSerialisesToV3Shape() throws JsonProcessingException {
		assertEquals(om.readTree("{\"type\":1,\"first_name\":\"Ada\",\"last_name\":\"Lovelace\"}"),
				om.valueToTree(new Author("Ada", "Lovelace")));
	}

	@Test
	public void firstNameOmittedWhenAbsent() throws JsonProcessingException {
		assertEquals(om.readTree("{\"type\":1,\"last_name\":\"Plato\"}"),
				om.valueToTree(new Author(null, "Plato")));
	}

}
