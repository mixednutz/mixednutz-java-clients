package org.springframework.social.bluesky.connect;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.social.bluesky.api.Bluesky;
import org.springframework.social.bluesky.api.impl.BlueskyTemplate;
import org.springframework.social.oauth2.AbstractOAuth2ServiceProvider;
import org.springframework.web.client.RestOperations;

/**
 * Bluesky as an OAuth2 service provider: {@link BlueskyOAuth2Template} gets and
 * refreshes the tokens (over the given RestTemplate), and each
 * {@link BlueskyTemplate} is an API binding for one access token.
 */
public class BlueskyServiceProvider extends AbstractOAuth2ServiceProvider<Bluesky> {

	private final String pdsHost;

	public BlueskyServiceProvider(RestTemplateBuilder restTemplateBuilder, String pdsHost) {
		this(restTemplateBuilder.build(), pdsHost);
	}

	public BlueskyServiceProvider(RestOperations oauthRest, String pdsHost) {
		super(new BlueskyOAuth2Template(oauthRest, pdsHost));
		this.pdsHost = pdsHost;
	}

	@Override
	public Bluesky getApi(String accessToken) {
		return accessToken != null
				? new BlueskyTemplate(accessToken, pdsHost)
				: new BlueskyTemplate(pdsHost);
	}

}
