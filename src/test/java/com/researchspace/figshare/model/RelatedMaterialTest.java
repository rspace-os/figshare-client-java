package com.researchspace.figshare.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public class RelatedMaterialTest {

	@Test
	public void unknownFieldsAreIgnoredByPlainObjectMapper() throws JsonProcessingException {
		String json = "{\"id\": 10432, \"identifier\": \"10.12345/plan.678\", \"is_linkout\": false}";

		RelatedMaterial material = new ObjectMapper().readValue(json, RelatedMaterial.class);

		assertEquals("10.12345/plan.678", material.getIdentifier());
	}

}
