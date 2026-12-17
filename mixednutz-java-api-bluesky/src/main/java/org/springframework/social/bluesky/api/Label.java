package org.springframework.social.bluesky.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * A label on an account or record (com.atproto.label.defs#label).
 * <p>
 * Self-labels such as {@code !no-unauthenticated} are set by the account
 * owner; others come from moderation services.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Label {

	/** The account owner asked not to be shown to logged-out viewers. */
	public static final String NO_UNAUTHENTICATED = "!no-unauthenticated";

	private String src;
	private String uri;
	private String val;

	public String getSrc() {
		return src;
	}

	public void setSrc(String src) {
		this.src = src;
	}

	public String getUri() {
		return uri;
	}

	public void setUri(String uri) {
		this.uri = uri;
	}

	public String getVal() {
		return val;
	}

	public void setVal(String val) {
		this.val = val;
	}

}
