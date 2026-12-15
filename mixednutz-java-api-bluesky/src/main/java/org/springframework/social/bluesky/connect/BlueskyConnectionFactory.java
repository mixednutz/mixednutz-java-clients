package org.springframework.social.bluesky.connect;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.social.bluesky.api.Bluesky;
import org.springframework.social.bluesky.api.impl.BlueskyTemplate;
import org.springframework.social.connect.support.OAuth2ConnectionFactory;
import org.springframework.social.oauth2.AccessGrant;

/**
 * OAuth2 connections to Bluesky. Connect with
 * <code>getOAuthOperations().exchangeCredentialsForAccess(handle, appPassword, null)</code>
 * and pass the grant to {@link #createConnection(AccessGrant)}. Stored
 * connections are rebuilt from their ConnectionData, and OAuth2Connection
 * refreshes them when they expire.
 */
public class BlueskyConnectionFactory extends OAuth2ConnectionFactory<Bluesky> {

	public static final String PROVIDER_ID = "bluesky";

	public BlueskyConnectionFactory(RestTemplateBuilder restTemplateBuilder, String pdsHost) {
		this(new BlueskyServiceProvider(restTemplateBuilder, pdsHost));
	}

	public BlueskyConnectionFactory(BlueskyServiceProvider serviceProvider) {
		super(PROVIDER_ID, serviceProvider, new BlueskyApiAdapter());
	}

	/**
	 * The account's DID, read from the access token, so making the connection
	 * doesn't need a profile lookup.
	 */
	@Override
	protected String extractProviderUserId(AccessGrant accessGrant) {
		return BlueskyTemplate.didFromAccessToken(accessGrant.getAccessToken());
	}

}
