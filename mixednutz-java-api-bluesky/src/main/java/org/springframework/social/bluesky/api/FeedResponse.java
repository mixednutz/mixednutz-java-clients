package org.springframework.social.bluesky.api;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Response of app.bsky.feed.getTimeline and app.bsky.feed.getAuthorFeed.
 * <p>
 * {@code cursor} continues to older items. {@code startCursor} (getTimeline
 * only) identifies the newest item of the page: pass it as {@code since} later
 * to get only newer items.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class FeedResponse {

	private String cursor;
	private String startCursor;
	private List<FeedViewPost> feed;

	public String getCursor() {
		return cursor;
	}

	public void setCursor(String cursor) {
		this.cursor = cursor;
	}

	public String getStartCursor() {
		return startCursor;
	}

	public void setStartCursor(String startCursor) {
		this.startCursor = startCursor;
	}

	public List<FeedViewPost> getFeed() {
		return feed;
	}

	public void setFeed(List<FeedViewPost> feed) {
		this.feed = feed;
	}

}
