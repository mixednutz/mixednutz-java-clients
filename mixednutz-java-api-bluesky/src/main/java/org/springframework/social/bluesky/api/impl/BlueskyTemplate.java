package org.springframework.social.bluesky.api.impl;

import java.net.URI;
import java.time.ZonedDateTime;

import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.social.bluesky.api.AtprotoOperations;
import org.springframework.social.bluesky.api.BlobResponse;
import org.springframework.social.bluesky.api.Bluesky;
import org.springframework.social.bluesky.api.FeedResponse;
import org.springframework.social.bluesky.api.Post;
import org.springframework.social.bluesky.api.Profile;
import org.springframework.social.bluesky.api.RecordResponse;
import org.springframework.social.oauth2.AbstractOAuth2ApiBinding;
import org.springframework.util.Assert;
import org.springframework.web.util.UriComponentsBuilder;

import com.auth0.jwt.JWT;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

/**
 * Bluesky API calls for one account: the Spring Social API binding, like
 * PatreonTemplate. With an access token (the session's accessJwt) every request
 * carries it as a Bearer token and goes to the PDS; without one, reads go to
 * the public AppView. Getting and refreshing the token is the connection's job
 * (see {@link org.springframework.social.bluesky.connect.BlueskyOAuth2Template}).
 */
public class BlueskyTemplate extends AbstractOAuth2ApiBinding implements Bluesky {
	
	static final String PUBLIC_API_URL = "https://public.api.bsky.app";
	
	private final String did;
	private final String pdsHost;
	
	private final AtprotoOperations atproto;
	
	/**
	 * Unauthenticated: public reads only.
	 */
	public BlueskyTemplate(String pdsHost) {
		super();
		this.did = null;
		this.pdsHost = pdsHost;
		this.atproto = new AtprotoTemplate(getRestTemplate(), false, pdsHost);
	}
	
	/**
	 * Authenticated as the account the access token belongs to.
	 * 
	 * @param accessToken not null (use {@link #BlueskyTemplate(String)} without one)
	 */
	public BlueskyTemplate(String accessToken, String pdsHost) {
		super(requireToken(accessToken));
		this.did = didFromAccessToken(accessToken);
		this.pdsHost = pdsHost;
		this.atproto = new AtprotoTemplate(getRestTemplate(), true, pdsHost);
	}
	
	private static String requireToken(String accessToken) {
		// A null token would otherwise be sent as "Bearer null"
		Assert.notNull(accessToken, "accessToken is required");
		return accessToken;
	}
	
	/**
	 * The account's DID: the <code>sub</code> claim of a Bluesky access token.
	 * Null for a null token.
	 */
	public static String didFromAccessToken(String accessToken) {
		if (accessToken == null) {
			return null;
		}
		return JWT.decode(accessToken).getSubject();
	}
	
	/**
	 * Writes dates as ISO-8601 strings, which the AT Protocol requires (the
	 * binding's default converter writes them as epoch numbers). Called from
	 * the super constructor, so it must not use instance fields.
	 */
	@Override
	protected MappingJackson2HttpMessageConverter getJsonMessageConverter() {
		ObjectMapper mapper = Jackson2ObjectMapperBuilder.json()
				.featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
				.build();
		return new MappingJackson2HttpMessageConverter(mapper);
	}

	@Override
	public AtprotoOperations getAtprotoOperations() {
		return atproto;
	}

	@Override
	public String getDid() {
		return did;
	}

	@Override
	public Profile getProfile(String actor) {
		URI uri = UriComponentsBuilder.fromUriString(getBaseUrl()+"/xrpc/app.bsky.actor.getProfile")
			.queryParam("actor", actor)
			.build().toUri();
		
		return getRestTemplate().getForObject(uri, Profile.class);
	}

	@Override
	public RecordResponse<Post> createPost(String text) {
		Post post = new Post();
		post.setType("app.bsky.feed.post");
		post.setText(text);
		post.setCreatedAt(ZonedDateTime.now());
		
		return createPost(post);
	}

	@Override
	public RecordResponse<Post> createPost(Post post) {
		return atproto.createRecord(did, "app.bsky.feed.post", post);
	}
	
	public BlobResponse uploadBlob(byte[] data, String mimeType) {
		return atproto.uploadBlob(data, mimeType);
	}

	@Override
	public RecordResponse<Post> getPost(String uri) {
		return atproto.getRecord(did, "app.bsky.feed.post", 
				getRecordKeyFromRecordUri(uri), Post.class);
	}
	
	private String getRecordKeyFromRecordUri(String uri) {
		return uri.substring(uri.lastIndexOf("/")+1);
	}

	@Override
	public FeedResponse getTimeline(Integer limit, String cursor, String since) {
		UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(getBaseUrl()+"/xrpc/app.bsky.feed.getTimeline");
		if (limit!=null) {
			builder.queryParam("limit", limit);
		}
		if (cursor!=null) {
			builder.queryParam("cursor", cursor);
		}
		if (since!=null) {
			builder.queryParam("since", since);
		}
		return getFeed(builder);
	}
	
	@Override
	public FeedResponse getAuthorFeed(String actor, Integer limit, String cursor) {
		UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(getBaseUrl()+"/xrpc/app.bsky.feed.getAuthorFeed")
				.queryParam("actor", actor);
		if (limit!=null) {
			builder.queryParam("limit", limit);
		}
		if (cursor!=null) {
			builder.queryParam("cursor", cursor);
		}
		return getFeed(builder);
	}
	
	private FeedResponse getFeed(UriComponentsBuilder builder) {
		// encode() so cursor values with reserved characters survive
		URI uri = builder.encode().build().toUri();
		return getRestTemplate().getForObject(uri, FeedResponse.class);
	}
	
	protected String getBaseUrl() {
		if (isAuthorized()) {
			return pdsHost;
		} else {
			return PUBLIC_API_URL;
		}
	}
	
	static class CreateRecordRequest {
		String repo;
		String collection;
		Object record;
		
		public CreateRecordRequest(String repo, String collection, Object record) {
			super();
			this.repo = repo;
			this.collection = collection;
			this.record = record;
		}

		public String getRepo() {
			return repo;
		}

		public void setRepo(String repo) {
			this.repo = repo;
		}

		public String getCollection() {
			return collection;
		}

		public void setCollection(String collection) {
			this.collection = collection;
		}

		public Object getRecord() {
			return record;
		}

		public void setRecord(Post record) {
			this.record = record;
		}
		
	}
	
	static class CreateRecordResponse {
		String uri;
		String cid;
		
		public CreateRecordResponse(String uri, String cid) {
			super();
			this.uri = uri;
			this.cid = cid;
		}
		public CreateRecordResponse() {
			super();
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
		
	}
	
	
}
