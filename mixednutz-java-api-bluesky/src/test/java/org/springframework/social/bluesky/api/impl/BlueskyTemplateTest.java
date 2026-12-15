package org.springframework.social.bluesky.api.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Instant;
import java.util.Date;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.social.bluesky.api.Profile;
import org.springframework.test.web.client.MockRestServiceServer;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;

public class BlueskyTemplateTest {

	static final String PDS = "https://pds.example.com";
	static final String DID = "did:plc:abc123";
	static final String PROFILE_JSON = "{\"did\":\"" + DID + "\",\"handle\":\"alice.example.com\"}";

	static String accessToken() {
		return JWT.create()
				.withSubject(DID)
				.withExpiresAt(Date.from(Instant.now().plusSeconds(7200)))
				.sign(Algorithm.HMAC256("test"));
	}

	@Test
	public void authorized_sendsBearerTokenToPds() {
		String token = accessToken();
		BlueskyTemplate bluesky = new BlueskyTemplate(token, PDS);
		MockRestServiceServer server = MockRestServiceServer.bindTo(bluesky.getRestTemplate()).build();
		server.expect(requestTo(PDS + "/xrpc/app.bsky.actor.getProfile?actor=" + DID))
			.andExpect(method(HttpMethod.GET))
			.andExpect(header("Authorization", "Bearer " + token))
			.andRespond(withSuccess(PROFILE_JSON, MediaType.APPLICATION_JSON));
		server.expect(requestTo(PDS + "/xrpc/com.atproto.repo.createRecord"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Authorization", "Bearer " + token))
			.andExpect(jsonPath("$.repo").value(DID))
			// The AT Protocol needs ISO dates, not epoch numbers
			.andExpect(jsonPath("$.record.createdAt").isString())
			.andRespond(withSuccess("{\"uri\":\"at://" + DID + "/app.bsky.feed.post/3abc\",\"cid\":\"bafy\"}",
					MediaType.APPLICATION_JSON));
		server.expect(requestTo(PDS + "/xrpc/com.atproto.repo.uploadBlob"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Authorization", "Bearer " + token))
			.andExpect(header("Content-Type", "image/png"))
			.andRespond(withSuccess("{\"blob\":{\"$type\":\"blob\",\"mimeType\":\"image/png\",\"size\":3}}",
					MediaType.APPLICATION_JSON));

		assertTrue(bluesky.isAuthorized());
		assertEquals(DID, bluesky.getDid());
		Profile profile = bluesky.getProfile(bluesky.getDid());
		assertEquals("alice.example.com", profile.getHandle());
		assertEquals("at://" + DID + "/app.bsky.feed.post/3abc", bluesky.createPost("hello").getUri());
		bluesky.uploadBlob(new byte[] {1, 2, 3}, "image/png");
		server.verify();
	}

	@Test
	public void unauthorized_readsFromPublicApiWithoutToken() {
		BlueskyTemplate bluesky = new BlueskyTemplate(PDS);
		MockRestServiceServer server = MockRestServiceServer.bindTo(bluesky.getRestTemplate()).build();
		server.expect(requestTo(BlueskyTemplate.PUBLIC_API_URL + "/xrpc/app.bsky.actor.getProfile?actor=alice.example.com"))
			.andExpect(headerDoesNotExist("Authorization"))
			.andRespond(withSuccess(PROFILE_JSON, MediaType.APPLICATION_JSON));

		assertFalse(bluesky.isAuthorized());
		assertNull(bluesky.getDid());
		assertEquals("alice.example.com", bluesky.getProfile("alice.example.com").getHandle());
		server.verify();
	}

	@Test
	public void nullToken_isRejected() {
		assertThrows(IllegalArgumentException.class, () -> new BlueskyTemplate(null, PDS));
	}

}
