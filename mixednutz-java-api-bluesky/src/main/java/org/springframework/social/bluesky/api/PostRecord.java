package org.springframework.social.bluesky.api;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Read-only view of a post record (app.bsky.feed.post) as it appears inside a
 * {@link PostView}. {@link Post} is the model used to create posts.
 * <p>
 * {@code createdAt} is kept as a String: it is set by the posting client, so
 * its format isn't guaranteed and shouldn't be able to break a whole feed page.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PostRecord {

	private String text;
	private String createdAt;
	private List<String> langs;

	public String getText() {
		return text;
	}

	public void setText(String text) {
		this.text = text;
	}

	public String getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(String createdAt) {
		this.createdAt = createdAt;
	}

	public List<String> getLangs() {
		return langs;
	}

	public void setLangs(List<String> langs) {
		this.langs = langs;
	}

}
