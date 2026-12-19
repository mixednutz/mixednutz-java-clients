package org.springframework.social.bluesky.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * One item of a feed (app.bsky.feed.defs#feedViewPost): the post, the reason
 * it's in the feed (e.g. a repost) when there is one, and the posts it replies
 * to when it's a reply.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class FeedViewPost {

	private PostView post;
	private FeedReason reason;
	private FeedReplyRef reply;

	public PostView getPost() {
		return post;
	}

	public void setPost(PostView post) {
		this.post = post;
	}

	public FeedReason getReason() {
		return reason;
	}

	public void setReason(FeedReason reason) {
		this.reason = reason;
	}

	public FeedReplyRef getReply() {
		return reply;
	}

	public void setReply(FeedReplyRef reply) {
		this.reply = reply;
	}

}
