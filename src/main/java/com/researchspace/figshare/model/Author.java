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

	/**
	 * @throws IllegalArgumentException if {@code lastName} is blank, because Figshare rejects a person without one.
	 * Only this constructor checks: Jackson reads authors through the setters, and an organisation author has no
	 * last name.
	 */
	public Author(String firstName, String lastName) {
		if (lastName == null || lastName.isBlank()) {
			throw new IllegalArgumentException("A Figshare author needs a last name");
		}
		this.firstName = firstName;
		this.lastName = lastName;
	}

}
