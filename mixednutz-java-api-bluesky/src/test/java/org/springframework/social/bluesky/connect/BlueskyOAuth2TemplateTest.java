package org.springframework.social.bluesky.connect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Instant;
import java.util.Date;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.social.oauth2.AccessGrant;
import org.springframework.social.oauth2.OAuth2Parameters;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;

public class BlueskyOAuth2TemplateTest {

	static final String PDS = "https://pds.example.com";
	static final String DID = "did:plc:abc123";

	private MockRestServiceServer server;
	private BlueskyOAuth2Template oauth;

	@BeforeEach
	public void setUp() {
		RestTemplate rest = new RestTemplate();
		server = MockRestServiceServer.bindTo(rest).build();
		oauth = new BlueskyOAuth2Template(rest, PDS);
	}

	static String jwt(String subject, Instant expiresAt) {
		return JWT.create()
				.withSubject(subject)
				.withExpiresAt(expiresAt != null ? Date.from(expiresAt) : null)
				.sign(Algorithm.HMAC256("test"));
	}

	static String sessionJson(String accessJwt, String refreshJwt) {
		// Extra fields (didDoc, active, ...) must be ignored
		return "{\"accessJwt\":\"" + accessJwt + "\",\"refreshJwt\":\"" + refreshJwt + "\","
				+ "\"handle\":\"alice.example.com\",\"did\":\"" + DID + "\","
				+ "\"didDoc\":{\"id\":\"" + DID + "\"},\"active\":true}";
	}

	@Test
	public void exchangeCredentialsForAccess_createsSession() {
		Instant expires = Instant.now().plusSeconds(7200);
		String access = jwt(DID, expires);
		String refresh = jwt(DID, Instant.now().plusSeconds(90L * 24 * 3600));
		server.expect(requestTo(PDS + "/xrpc/com.atproto.server.createSession"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.identifier").value("alice.example.com"))
			.andExpect(jsonPath("$.password").value("app-pass-word"))
			.andRespond(withSuccess(sessionJson(access, refresh), MediaType.APPLICATION_JSON));

		AccessGrant grant = oauth.exchangeCredentialsForAccess("alice.example.com", "app-pass-word", null);

		server.verify();
		assertEquals(access, grant.getAccessToken());
		assertEquals(refresh, grant.getRefreshToken());
		assertNull(grant.getScope());
		// Expires the margin before the token does
		long expected = expires.toEpochMilli() - BlueskyOAuth2Template.EXPIRY_MARGIN_SECONDS * 1000;
		assertTrue(Math.abs(grant.getExpireTime() - expected) < 5000,
				"expireTime " + grant.getExpireTime() + " vs " + expected);
	}

	@Test
	public void exchangeCredentialsForAccess_badPassword() {
		server.expect(requestTo(PDS + "/xrpc/com.atproto.server.createSession"))
			.andRespond(withStatus(HttpStatus.UNAUTHORIZED)
					.contentType(MediaType.APPLICATION_JSON)
					.body("{\"error\":\"AuthenticationRequired\",\"message\":\"Invalid identifier or password\"}"));

		assertThrows(HttpClientErrorException.Unauthorized.class,
				() -> oauth.exchangeCredentialsForAccess("alice.example.com", "wrong", null));
	}

	@Test
	public void refreshAccess_sendsRefreshTokenAndReturnsRotatedTokens() {
		String oldRefresh = jwt(DID, Instant.now().plusSeconds(3600));
		String newAccess = jwt(DID, Instant.now().plusSeconds(7200));
		String newRefresh = jwt(DID + "-rotated", Instant.now().plusSeconds(7200));
		server.expect(requestTo(PDS + "/xrpc/com.atproto.server.refreshSession"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Authorization", "Bearer " + oldRefresh))
			.andRespond(withSuccess(sessionJson(newAccess, newRefresh), MediaType.APPLICATION_JSON));

		AccessGrant grant = oauth.refreshAccess(oldRefresh, null);

		server.verify();
		assertEquals(newAccess, grant.getAccessToken());
		assertEquals(newRefresh, grant.getRefreshToken());
	}

	@Test
	public void expiresIn() {
		assertNull(BlueskyOAuth2Template.expiresIn(jwt(DID, null)));
		assertEquals(0L, BlueskyOAuth2Template.expiresIn(jwt(DID, Instant.now().minusSeconds(10))));
		long in = BlueskyOAuth2Template.expiresIn(jwt(DID, Instant.now().plusSeconds(600)));
		assertTrue(in > 530 && in <= 540, "expiresIn " + in);
	}

	@Test
	public void redirectGrantsAreUnsupported() {
		assertThrows(UnsupportedOperationException.class, () -> oauth.buildAuthorizeUrl(new OAuth2Parameters()));
		assertThrows(UnsupportedOperationException.class, () -> oauth.exchangeForAccess("code", "https://x", null));
		assertThrows(UnsupportedOperationException.class, () -> oauth.authenticateClient());
	}

}
