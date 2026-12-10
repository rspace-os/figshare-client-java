package com.researchspace.figshare.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.researchspace.figshare.converters.StringToUrlDeserialiser;
import java.net.URL;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Article returned from Figshare
 * @author rspace
 *
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder()
public class ArticlePresenter {

	/** Item metadata; Figshare V3 returns it only under {@code fields}. */
	private Fields fields;

	@JsonProperty("url_public_html")
	@JsonDeserialize(using = StringToUrlDeserialiser.class)
	private URL publicURL;

	@JsonProperty("url_private_html")
	@JsonDeserialize(using = StringToUrlDeserialiser.class)
	private URL privateURL;

	@JsonProperty("url_public_api")
	@JsonDeserialize(using = StringToUrlDeserialiser.class)
	private URL publicApiURL;

	@JsonProperty("url_private_api")
	@JsonDeserialize(using = StringToUrlDeserialiser.class)
	private URL privateApiURL;

	@Data
	public static class Fields {
		private String title;
		private String description;
		private List<Author> authors;
		private List<FigshareCategory> categories;
		private List<String> keywords;
		private FigshareLicense licence;
		@JsonProperty("related_materials")
		private List<RelatedMaterial> relatedMaterials;
	}

}
