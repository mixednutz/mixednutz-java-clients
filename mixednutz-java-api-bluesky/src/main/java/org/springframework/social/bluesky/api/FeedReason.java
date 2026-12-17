package org.springframework.social.bluesky.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Why an item is in a feed (app.bsky.feed.defs#reasonRepost or #reasonPin).
 * For a repost, {@code by} is the account that reposted and {@code indexedAt}
 * is when it was reposted.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class FeedReason {

	public static final String REPOST = "app.bsky.feed.defs#reasonRepost";
	public static final String PIN = "app.bsky.feed.defs#reasonPin";

	@JsonProperty("$type")
	private String type;
	private Profile by;
	private String uri;
	private String cid;
	private String indexedAt;

	@JsonIgnore
	public boolean isRepost() {
		return REPOST.equals(type);
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public Profile getBy() {
		return by;
	}

	public void setBy(Profile by) {
		this.by = by;
	}

	public String getUri() {
		return uri;
	}

	public void setUri(String uri) {
		this.uri = uri;
	}

	public String getCid() {
		return cid;
	}

	public void setCid(String cid) {
		this.cid = cid;
	}

	public String getIndexedAt() {
		return indexedAt;
	}

	public void setIndexedAt(String indexedAt) {
		this.indexedAt = indexedAt;
	}

}
