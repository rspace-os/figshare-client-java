package com.researchspace.figshare.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A resource related to an article, such as a data management plan.
 * Figshare defines the allowed values of identifierType (e.g. DOI, URL) and
 * relation (e.g. IsDocumentedBy); they are passed through as text.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@JsonInclude(Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class RelatedMaterial {

	private String identifier;

	@JsonProperty("identifier_type")
	private String identifierType;

	private String relation;

	private String title;

}
