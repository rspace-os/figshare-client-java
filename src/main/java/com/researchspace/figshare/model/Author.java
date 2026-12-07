package com.researchspace.figshare.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;
import lombok.NoArgsConstructor;
/**
 * A person author of a Figshare item. Figshare V3 needs a last name; the first name is optional.
 * @author rspace
 *
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Author {

	/** Figshare's author type code for a person. */
	private int type = 1;

	@JsonProperty("first_name")
	@JsonInclude(Include.NON_EMPTY)
	private String firstName;

	@JsonProperty("last_name")
	private String lastName;

	public Author(String firstName, String lastName) {
		this.firstName = firstName;
		this.lastName = lastName;
	}

}
