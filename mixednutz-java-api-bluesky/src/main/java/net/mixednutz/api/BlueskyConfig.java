package net.mixednutz.api;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.social.bluesky.api.Bluesky;
import org.springframework.social.bluesky.connect.BlueskyConnectionFactory;
import org.springframework.social.connect.web.CredentialsCallback;
import org.springframework.social.connect.web.CredentialsInterceptor;

import net.mixednutz.api.bluesky.provider.BlueskyProvider;
import net.mixednutz.api.provider.IOauth2Credentials;

@Profile("bluesky")
@Configuration
@ConfigurationProperties(prefix="mixednutz.social")
@ComponentScan("net.mixednutz.bluesky")
public class BlueskyConfig {
	
	private BlueskyConnectionProperties bluesky= new BlueskyConnectionProperties();
	
	@Bean
	public BlueskyConnectionFactory blueskyConnectionFactory(RestTemplateBuilder restTemplateBuilder) {
		return new BlueskyConnectionFactory(restTemplateBuilder, bluesky.pdsHost);
	}
	@Bean
	public BlueskyProvider blueskyService(RestTemplateBuilder restTemplateBuilder) {
		return new BlueskyProvider(blueskyConnectionFactory(restTemplateBuilder), getBluesky());
	}
	
	@Bean
	public CredentialsInterceptor<Bluesky, IOauth2Credentials> blueskyCredentialsInterceptor(CredentialsCallback callback) {
		return new BlueskyCredentialsInterceptor(callback);
	}
	
	public BlueskyConnectionProperties getBluesky() {
		return bluesky;
	}
	public void setBluesky(BlueskyConnectionProperties bluesky) {
		this.bluesky = bluesky;
	}
	
	public static class BlueskyCredentialsInterceptor extends CredentialsInterceptor<Bluesky, IOauth2Credentials> {

		public BlueskyCredentialsInterceptor(CredentialsCallback callback) {
			super(Bluesky.class, IOauth2Credentials.class, callback);
		}
		
	}

	public static class BlueskyConnectionProperties {
		
		/*
		 * handle + password: no longer used to connect (each feed stores its own
		 * tokens). Kept only so the app server can convert feeds connected before
		 * the OAuth2 change; remove once that has run.
		 */
		private String handle;
		private String password;
		private String pdsHost;
		private String embedMetadataServiceUrl;
		
		public String getHandle() {
			return handle;
		}
		public void setHandle(String handle) {
			this.handle = handle;
		}
		public String getPassword() {
			return password;
		}
		public void setPassword(String password) {
			this.password = password;
		}
		public String getPdsHost() {
			return pdsHost;
		}
		public void setPdsHost(String pdsHost) {
			this.pdsHost = pdsHost;
		}
		public String getEmbedMetadataServiceUrl() {
			return embedMetadataServiceUrl;
		}
		public void setEmbedMetadataServiceUrl(String embedMetadataServiceUrl) {
			this.embedMetadataServiceUrl = embedMetadataServiceUrl;
		}
				
	}

}
