package org.springframework.social.bluesky.api;

public interface Bluesky {
	
	/**
	 * The DID of the account this API is bound to (null without a token).
	 */
	String getDid();
	
	Profile getProfile(String actor);
	
	RecordResponse<Post> createPost(String text);
	
	RecordResponse<Post> createPost(Post post);
	
	BlobResponse uploadBlob(byte[] data, String mimeType);
	
	RecordResponse<Post> getPost(String uri);
	
	/**
	 * The authenticated account's home timeline (app.bsky.feed.getTimeline),
	 * newest first.
	 * 
	 * @param limit 1-100, or null for the server default (50)
	 * @param cursor continue to items older than this cursor (from a previous
	 *        response's {@code cursor}), or null
	 * @param since only items newer than this cursor (from a previous
	 *        response's {@code startCursor}), or null
	 */
	FeedResponse getTimeline(Integer limit, String cursor, String since);
	
	/**
	 * Posts and reposts by an account (app.bsky.feed.getAuthorFeed), newest
	 * first. Unlike getTimeline there is no {@code since}.
	 * 
	 * @param actor handle or DID
	 * @param limit 1-100, or null for the server default (50)
	 * @param cursor continue to items older than this cursor, or null
	 */
	FeedResponse getAuthorFeed(String actor, Integer limit, String cursor);
	
	AtprotoOperations getAtprotoOperations();
	
}
