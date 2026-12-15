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
	
	AtprotoOperations getAtprotoOperations();
	
}
