package com.researchspace.figshare.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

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

	@Test
	public void blankLastNameIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> new Author("Ada", null));
		assertThrows(IllegalArgumentException.class, () -> new Author("Ada", " "));
	}

	@Test
	public void organisationAuthorWithoutLastNameStillReads() throws JsonProcessingException {
		Author org = om.readValue("{\"type\":2,\"name\":\"ResearchSpace Ltd\"}", Author.class);
		assertEquals(2, org.getType());
	}

}
