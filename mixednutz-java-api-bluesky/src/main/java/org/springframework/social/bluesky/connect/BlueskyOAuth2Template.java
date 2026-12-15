package org.springframework.social.bluesky.connect;

import java.time.Instant;
import java.util.Date;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.RequestEntity;
import org.springframework.social.oauth2.AccessGrant;
import org.springframework.social.oauth2.GrantType;
import org.springframework.social.oauth2.OAuth2Operations;
import org.springframework.social.oauth2.OAuth2Parameters;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestOperations;

import com.auth0.jwt.JWT;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.auth0.jwt.interfaces.DecodedJWT;

/**
 * The OAuth2 "dance" for Bluesky, done with the AT Protocol's session
 * endpoints instead of an OAuth2 token endpoint:
 * <ul>
 * <li>{@link #exchangeCredentialsForAccess} is the password grant: a handle (or
 * DID / email) and an app password go to
 * <code>com.atproto.server.createSession</code></li>
 * <li>{@link #refreshAccess} sends the refresh token to
 * <code>com.atproto.server.refreshSession</code>. Bluesky rotates the refresh
 * token, so the grant's new refresh token must replace the old one.</li>
 * </ul>
 * The redirect-based grants aren't supported: they need atproto OAuth (PAR,
 * PKCE, DPoP), which this client doesn't implement yet.
 */
public class BlueskyOAuth2Template implements OAuth2Operations {

	private static final Logger LOG = LoggerFactory.getLogger(BlueskyOAuth2Template.class);

	/**
	 * The access token counts as expired this long before its real expiry, so
	 * a token doesn't run out between the expiry check and the request.
	 */
	static final long EXPIRY_MARGIN_SECONDS = 60;

	static final String CREATE_SESSION_PATH = "/xrpc/com.atproto.server.createSession";
	static final String REFRESH_SESSION_PATH = "/xrpc/com.atproto.server.refreshSession";

	private final RestOperations rest;
	private final String pdsHost;

	public BlueskyOAuth2Template(RestOperations rest, String pdsHost) {
		super();
		this.rest = rest;
		this.pdsHost = pdsHost;
	}

	@Override
	public AccessGrant exchangeCredentialsForAccess(String username, String password,
			MultiValueMap<String, String> additionalParameters) {
		RequestEntity<LoginRequest> request = RequestEntity
				.post(pdsHost + CREATE_SESSION_PATH)
				.body(new LoginRequest(username, password));
		AccessGrant grant = createAccessGrant(rest.exchange(request, SessionResponse.class).getBody());
		LOG.info("Bluesky session created for {} at {}. Access token expires {}",
				didOf(grant), pdsHost, expiry(grant));
		return grant;
	}

	@Override
	public AccessGrant refreshAccess(String refreshToken, MultiValueMap<String, String> additionalParameters) {
		RequestEntity<Void> request = RequestEntity
				.post(pdsHost + REFRESH_SESSION_PATH)
				.header("Authorization", "Bearer " + refreshToken)
				.build();
		AccessGrant grant = createAccessGrant(rest.exchange(request, SessionResponse.class).getBody());
		LOG.info("Bluesky session refreshed for {}. Access token expires {}", didOf(grant), expiry(grant));
		return grant;
	}

	private static String didOf(AccessGrant grant) {
		return JWT.decode(grant.getAccessToken()).getSubject();
	}

	private static Object expiry(AccessGrant grant) {
		return grant.getExpireTime() != null ? Instant.ofEpochMilli(grant.getExpireTime()) : "never";
	}

	@Override
	public AccessGrant refreshAccess(String refreshToken, String scope,
			MultiValueMap<String, String> additionalParameters) {
		return refreshAccess(refreshToken, additionalParameters);
	}

	AccessGrant createAccessGrant(SessionResponse session) {
		if (session == null || session.getAccessJwt() == null) {
			throw new IllegalStateException("Bluesky returned no session");
		}
		return new AccessGrant(session.getAccessJwt(), null, session.getRefreshJwt(),
				expiresIn(session.getAccessJwt()));
	}

	/**
	 * Seconds until the access token expires (less the margin), read from its
	 * <code>exp</code> claim. Null when the token has no expiry.
	 */
	static Long expiresIn(String accessJwt) {
		DecodedJWT jwt = JWT.decode(accessJwt);
		Date expiresAt = jwt.getExpiresAt();
		if (expiresAt == null) {
			return null;
		}
		long seconds = expiresAt.toInstant().getEpochSecond() - Instant.now().getEpochSecond()
				- EXPIRY_MARGIN_SECONDS;
		return Math.max(0, seconds);
	}

	// Redirect-based grants: not available without atproto OAuth

	@Override
	public String buildAuthorizeUrl(OAuth2Parameters parameters) {
		throw unsupported();
	}

	@Override
	public String buildAuthorizeUrl(GrantType grantType, OAuth2Parameters parameters) {
		throw unsupported();
	}

	@Override
	public String buildAuthenticateUrl(OAuth2Parameters parameters) {
		throw unsupported();
	}

	@Override
	public String buildAuthenticateUrl(GrantType grantType, OAuth2Parameters parameters) {
		throw unsupported();
	}

	@Override
	public AccessGrant exchangeForAccess(String authorizationCode, String redirectUri,
			MultiValueMap<String, String> additionalParameters) {
		throw unsupported();
	}

	@Override
	public AccessGrant authenticateClient() {
		throw unsupported();
	}

	@Override
	public AccessGrant authenticateClient(String scope) {
		throw unsupported();
	}

	private UnsupportedOperationException unsupported() {
		return new UnsupportedOperationException(
				"Bluesky connects with a handle and app password (exchangeCredentialsForAccess)");
	}

	static class LoginRequest {
		private final String identifier;
		private final String password;

		LoginRequest(String identifier, String password) {
			super();
			this.identifier = identifier;
			this.password = password;
		}

		public String getIdentifier() {
			return identifier;
		}

		public String getPassword() {
			return password;
		}
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	static class SessionResponse {
		private String accessJwt;
		private String refreshJwt;
		private String handle;
		private String did;

		public String getAccessJwt() {
			return accessJwt;
		}

		public void setAccessJwt(String accessJwt) {
			this.accessJwt = accessJwt;
		}

		public String getRefreshJwt() {
			return refreshJwt;
		}

		public void setRefreshJwt(String refreshJwt) {
			this.refreshJwt = refreshJwt;
		}

		public String getHandle() {
			return handle;
		}

		public void setHandle(String handle) {
			this.handle = handle;
		}

		public String getDid() {
			return did;
		}

		public void setDid(String did) {
			this.did = did;
		}
	}

}
