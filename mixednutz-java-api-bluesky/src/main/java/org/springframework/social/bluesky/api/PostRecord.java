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
	private ReplyRef reply;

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

	public ReplyRef getReply() {
		return reply;
	}

	public void setReply(ReplyRef reply) {
		this.reply = reply;
	}

	/**
	 * The record's own reply field (app.bsky.feed.post#replyRef): the URIs of
	 * the posts it replies to. Present on every reply, even when the feed
	 * doesn't include the thread's posts.
	 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public static class ReplyRef {

		private StrongRef root;
		private StrongRef parent;

		public StrongRef getRoot() {
			return root;
		}

		public void setRoot(StrongRef root) {
			this.root = root;
		}

		public StrongRef getParent() {
			return parent;
		}

		public void setParent(StrongRef parent) {
			this.parent = parent;
		}

	}

	/**
	 * A post's URI and CID (com.atproto.repo.strongRef).
	 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public static class StrongRef {

		private String uri;
		private String cid;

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

	}

}
