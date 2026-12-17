package org.springframework.social.bluesky.api;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * A post as returned in feeds (app.bsky.feed.defs#postView).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PostView {

	private String uri;
	private String cid;
	private Profile author;
	private PostRecord record;
	private Integer replyCount;
	private Integer repostCount;
	private Integer likeCount;
	private Integer quoteCount;
	private String indexedAt;
	private List<Label> labels;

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

	public Profile getAuthor() {
		return author;
	}

	public void setAuthor(Profile author) {
		this.author = author;
	}

	public PostRecord getRecord() {
		return record;
	}

	public void setRecord(PostRecord record) {
		this.record = record;
	}

	public Integer getReplyCount() {
		return replyCount;
	}

	public void setReplyCount(Integer replyCount) {
		this.replyCount = replyCount;
	}

	public Integer getRepostCount() {
		return repostCount;
	}

	public void setRepostCount(Integer repostCount) {
		this.repostCount = repostCount;
	}

	public Integer getLikeCount() {
		return likeCount;
	}

	public void setLikeCount(Integer likeCount) {
		this.likeCount = likeCount;
	}

	public Integer getQuoteCount() {
		return quoteCount;
	}

	public void setQuoteCount(Integer quoteCount) {
		this.quoteCount = quoteCount;
	}

	public String getIndexedAt() {
		return indexedAt;
	}

	public void setIndexedAt(String indexedAt) {
		this.indexedAt = indexedAt;
	}

	public List<Label> getLabels() {
		return labels;
	}

	public void setLabels(List<Label> labels) {
		this.labels = labels;
	}

}
