package org.springframework.social.bluesky.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The thread a feed item replies to (app.bsky.feed.defs#replyRef): the post it
 * answers directly ({@code parent}) and the post that started the thread
 * ({@code root}).
 * <p>
 * Either one can be a deleted post (notFound) or a post from a blocked account
 * (blocked) instead of a full post view: see {@link PostView#isViewable()}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class FeedReplyRef {

	private PostView root;
	private PostView parent;

	public PostView getRoot() {
		return root;
	}

	public void setRoot(PostView root) {
		this.root = root;
	}

	public PostView getParent() {
		return parent;
	}

	public void setParent(PostView parent) {
		this.parent = parent;
	}

}
