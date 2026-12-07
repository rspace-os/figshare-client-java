package com.researchspace.figshare.model;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Singular;
/**
 * Object to post to Figshare. It is sent as a V3 item: {@code tags} travel as {@code keywords}
 * and {@code license} as {@code licence.id}.
 * @author rspace
 *
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder()
public class ArticlePost {

	String title, description;

	private @Singular List<Author> authors;

	private @Singular List<Long> categories;

	private @Builder.Default List<String> tags = new ArrayList<>();

	private Integer license;

	/** Left out of the request when empty, so Figshare sees no related_materials field. */
	@JsonProperty("related_materials")
	@JsonInclude(Include.NON_EMPTY)
	private @Singular List<RelatedMaterial> relatedMaterials;

}
