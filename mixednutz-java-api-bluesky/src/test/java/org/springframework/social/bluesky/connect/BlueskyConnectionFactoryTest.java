package org.springframework.social.bluesky.connect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.social.bluesky.connect.BlueskyOAuth2TemplateTest.DID;
import static org.springframework.social.bluesky.connect.BlueskyOAuth2TemplateTest.PDS;
import static org.springframework.social.bluesky.connect.BlueskyOAuth2TemplateTest.jwt;
import static org.springframework.social.bluesky.connect.BlueskyOAuth2TemplateTest.sessionJson;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.social.ExpiredAuthorizationException;
import org.springframework.social.bluesky.api.Bluesky;
import org.springframework.social.bluesky.api.impl.BlueskyTemplate;
import org.springframework.social.connect.Connection;
import org.springframework.social.connect.ConnectionData;
import org.springframework.social.oauth2.AccessGrant;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

/**
 * The OAuth2 connection lifecycle as the app server uses it: connect with a
 * password grant, store the ConnectionData, rebuild the connection from it,
 * refresh it once expired, and call the API with the current token.
 */
public class BlueskyConnectionFactoryTest {

	private MockRestServiceServer server;
	private BlueskyConnectionFactory factory;

	@BeforeEach
	public void setUp() {
		// A plain RestTemplate for login/refresh: the API binding's own Jackson
		// setup is what the post below must use
		RestTemplate rest = new RestTemplate();
		server = MockRestServiceServer.bindTo(rest).build();
		ClientHttpRequestFactory mockServerFactory = rest.getRequestFactory();
		factory = new BlueskyConnectionFactory(new BlueskyServiceProvider(rest, PDS) {
			@Override
			public Bluesky getApi(String accessToken) {
				// Each API binding has its own RestTemplate (with the Bearer
				// interceptor); send its requests to the same mock server
				BlueskyTemplate api = (BlueskyTemplate) super.getApi(accessToken);
				api.setRequestFactory(mockServerFactory);
				return api;
			}
		});
	}

	static final String PROFILE_JSON = "{\"did\":\"" + DID + "\",\"handle\":\"alice.example.com\","
			+ "\"displayName\":\"Alice\",\"avatar\":\"https://cdn.example.com/a.jpg\"}";

	/** createData() looks up the display name and image once per connection */
	private void expectProfileLookup(String accessToken) {
		server.expect(requestTo(PDS + "/xrpc/app.bsky.actor.getProfile?actor=" + DID))
			.andExpect(method(HttpMethod.GET))
			.andExpect(header("Authorization", "Bearer " + accessToken))
			.andRespond(withSuccess(PROFILE_JSON, MediaType.APPLICATION_JSON));
	}

	@Test
	public void createConnection_fromPasswordGrant() {
		String access = jwt(DID, Instant.now().plusSeconds(7200));
		String refresh = jwt(DID, Instant.now().plusSeconds(3600 * 24));
		AccessGrant grant = new AccessGrant(access, null, refresh, 7140L);

		Connection<Bluesky> connection = factory.createConnection(grant);

		assertEquals("bluesky", connection.getKey().getProviderId());
		assertEquals(DID, connection.getKey().getProviderUserId());
		assertEquals(DID, connection.getApi().getDid());
		assertFalse(connection.hasExpired());
		expectProfileLookup(access);
		ConnectionData data = connection.createData();
		server.verify();
		assertEquals("Alice", data.getDisplayName());
		assertEquals("https://cdn.example.com/a.jpg", data.getImageUrl());
		assertEquals(access, data.getAccessToken());
		assertEquals(refresh, data.getRefreshToken());
		assertEquals(grant.getExpireTime(), data.getExpireTime());
	}

	@Test
	public void storedConnection_refreshesAndPostsWithNewToken() {
		String oldAccess = jwt(DID, Instant.now().minusSeconds(30));
		String oldRefresh = jwt(DID, Instant.now().plusSeconds(3600));
		ConnectionData stored = new ConnectionData("bluesky", null, null, null, null,
				oldAccess, null, oldRefresh, System.currentTimeMillis() - 1000);

		Connection<Bluesky> connection = factory.createConnection(stored);
		assertTrue(connection.hasExpired());
		// The API refuses calls until the connection is refreshed
		assertThrows(ExpiredAuthorizationException.class, () -> connection.getApi().createPost("too early"));

		String newAccess = jwt(DID, Instant.now().plusSeconds(7200));
		String newRefresh = jwt(DID + "-next", Instant.now().plusSeconds(7200));
		server.expect(requestTo(PDS + "/xrpc/com.atproto.server.refreshSession"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Authorization", "Bearer " + oldRefresh))
			.andRespond(withSuccess(sessionJson(newAccess, newRefresh), MediaType.APPLICATION_JSON));
		// No profile lookup: a stored connection already has its values
		server.expect(requestTo(PDS + "/xrpc/com.atproto.repo.createRecord"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Authorization", "Bearer " + newAccess))
			.andExpect(jsonPath("$.repo").value(DID))
			.andExpect(jsonPath("$.collection").value("app.bsky.feed.post"))
			.andExpect(jsonPath("$.record.text").value("hello"))
			// Dates go out as ISO strings, not epoch numbers
			.andExpect(jsonPath("$.record.createdAt").isString())
			.andRespond(withSuccess("{\"uri\":\"at://" + DID + "/app.bsky.feed.post/3abc\",\"cid\":\"bafy\"}",
					MediaType.APPLICATION_JSON));

		connection.refresh();
		assertFalse(connection.hasExpired());
		ConnectionData refreshed = connection.createData();
		assertEquals(newAccess, refreshed.getAccessToken());
		assertEquals(newRefresh, refreshed.getRefreshToken());

		assertEquals("at://" + DID + "/app.bsky.feed.post/3abc",
				connection.getApi().createPost("hello").getUri());
		server.verify();
	}

}
