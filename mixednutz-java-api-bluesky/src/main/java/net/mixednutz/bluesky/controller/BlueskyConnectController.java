package net.mixednutz.bluesky.controller;

import java.util.Collections;
import java.util.List;

import jakarta.annotation.PostConstruct;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.GenericTypeResolver;
import org.springframework.social.bluesky.connect.BlueskyConnectionFactory;
import org.springframework.social.connect.Connection;
import org.springframework.social.connect.ConnectionFactory;
import org.springframework.social.connect.ConnectionRepository;
import org.springframework.social.connect.DuplicateConnectionException;
import org.springframework.social.connect.web.ConnectInterceptor;
import org.springframework.social.oauth2.AccessGrant;
import org.springframework.stereotype.Controller;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.WebRequest;

@Controller
@RequestMapping("/connect")
public class BlueskyConnectController {

	private static final Logger LOG = LoggerFactory.getLogger(BlueskyConnectController.class);

	public static final String HANDLE_PARAM = "handle";
	public static final String APP_PASSWORD_PARAM = "appPassword";

	private final BlueskyConnectionFactory connectionFactory;
	
	private final ConnectionRepository connectionRepository;
	
	private final MultiValueMap<Class<?>, ConnectInterceptor<?>> connectInterceptors = new LinkedMultiValueMap<Class<?>, ConnectInterceptor<?>>();
	
	@Autowired
	private List<ConnectInterceptor<?>> autowiredConnectInterceptors;

	@Autowired
	public BlueskyConnectController(BlueskyConnectionFactory connectionFactory,
			ConnectionRepository connectionRepository) {
		super();
		this.connectionFactory = connectionFactory;
		this.connectionRepository = connectionRepository;
	}
	
	public void addInterceptor(ConnectInterceptor<?> interceptor) {
		Class<?> serviceApiType = GenericTypeResolver.resolveTypeArgument(interceptor.getClass(), ConnectInterceptor.class);
		connectInterceptors.add(serviceApiType, interceptor);
	}

	/**
	 * Connects a Bluesky account with the OAuth2 password grant: the form's
	 * handle and app password are exchanged for tokens once, and only the
	 * tokens are stored (by the credentials interceptor).
	 */
	@RequestMapping(value="/bluesky", method=RequestMethod.POST)
	public String connect(NativeWebRequest request) {
		String handle = request.getParameter(HANDLE_PARAM);
		String appPassword = request.getParameter(APP_PASSWORD_PARAM);
		if (!StringUtils.hasText(handle) || !StringUtils.hasText(appPassword)) {
			LOG.warn("Bluesky connect without a handle or app password");
			return "redirect:/";
		}
		MultiValueMap<String, String> parameters = new LinkedMultiValueMap<String, String>();
		preConnect(connectionFactory, parameters, request);

		AccessGrant grant;
		try {
			grant = connectionFactory.getOAuthOperations()
					.exchangeCredentialsForAccess(handle.trim(), appPassword.trim(), null);
		} catch (HttpClientErrorException e) {
			LOG.warn("Bluesky login for {} failed: {}", handle, e.getStatusCode());
			return "redirect:/";
		}
		Connection<?> connection = connectionFactory.createConnection(grant);
		addConnection(connection, connectionFactory, request);
		return "redirect:/";
	}
	
	@PostConstruct
	public void addInterceptors() {
		for (ConnectInterceptor<?> connectInterceptor: this.autowiredConnectInterceptors) {
			this.addInterceptor(connectInterceptor);
		}
	}
	
	private void addConnection(Connection<?> connection, ConnectionFactory<?> connectionFactory, WebRequest request) {
		try {
			connectionRepository.addConnection(connection);
		} catch (DuplicateConnectionException e) {
			// Reconnecting the same account: the tokens are new
			connectionRepository.updateConnection(connection);
		}
		postConnect(connectionFactory, connection, request);
	}
	
	@SuppressWarnings({ "rawtypes", "unchecked" })
	private void preConnect(ConnectionFactory<?> connectionFactory, MultiValueMap<String, String> parameters, WebRequest request) {
		for (ConnectInterceptor interceptor : interceptingConnectionsTo(connectionFactory)) {
			interceptor.preConnect(connectionFactory, parameters, request);
		}
	}
	
	@SuppressWarnings({ "rawtypes", "unchecked" })
	private void postConnect(ConnectionFactory<?> connectionFactory, Connection<?> connection, WebRequest request) {
		for (ConnectInterceptor interceptor : interceptingConnectionsTo(connectionFactory)) {
			interceptor.postConnect(connection, request);
		}
	}

	private List<ConnectInterceptor<?>> interceptingConnectionsTo(ConnectionFactory<?> connectionFactory) {
		Class<?> serviceType = GenericTypeResolver.resolveTypeArgument(connectionFactory.getClass(), ConnectionFactory.class);
		List<ConnectInterceptor<?>> typedInterceptors = connectInterceptors.get(serviceType);
		if (typedInterceptors == null) {
			typedInterceptors = Collections.emptyList();
		}
		return typedInterceptors;
	}

}
