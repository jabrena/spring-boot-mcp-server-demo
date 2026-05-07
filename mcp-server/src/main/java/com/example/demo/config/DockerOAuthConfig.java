package com.example.demo.config;

import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.RemoteJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.net.MalformedURLException;
import java.net.URI;

/**
 * Docker-profile OAuth2 configuration.
 *
 * <p>Spring Boot's auto-configured {@link ClientRegistrationRepository} and {@link JwtDecoder}
 * use {@code issuer-uri} to perform OIDC discovery. Inside Docker, {@code keycloak:8080} is the
 * container-reachable address, but KC_HOSTNAME=http://localhost:8090 makes Keycloak advertise
 * {@code localhost:8090} as its issuer — those two do not match, causing a startup failure.
 *
 * <p>Providing these beans explicitly causes Spring Boot to back off its auto-configuration.
 * The {@link ClientRegistration} wires the browser-visible {@code authorizationUri} to
 * {@code localhost:8090} (reachable from the host) and all server-side endpoints to
 * {@code keycloak:8080} (reachable inside the Compose network). The {@link JwtDecoder}
 * fetches JWK keys from the Compose-internal address without validating the issuer claim,
 * which is appropriate for a local demo environment.
 */
@Configuration
@Profile("docker")
class DockerOAuthConfig {

	@Value("${spring.security.oauth2.client.registration.keycloak.client-id}")
	private String clientId;

	@Value("${spring.security.oauth2.client.registration.keycloak.client-secret}")
	private String clientSecret;

	@Value("${spring.security.oauth2.client.registration.keycloak.scope:openid,profile,email}")
	private String scope;

	/** Browser-visible login URL: must use the host-accessible address. */
	@Value("${app.docker.keycloak.authorization-uri:http://localhost:8090/realms/demo/protocol/openid-connect/auth}")
	private String authorizationUri;

	/** All server-side endpoints: use the Compose service name (container-reachable). */
	@Value("${app.docker.keycloak.backend-base-uri:http://keycloak:8080/realms/demo}")
	private String backendBaseUri;

	@Bean
	ClientRegistrationRepository clientRegistrationRepository() {
		ClientRegistration keycloak = ClientRegistration
				.withRegistrationId("keycloak")
				.clientId(clientId)
				.clientSecret(clientSecret)
				.scope(scope.split(","))
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
				.authorizationUri(authorizationUri)
				.tokenUri(backendBaseUri + "/protocol/openid-connect/token")
				.jwkSetUri(backendBaseUri + "/protocol/openid-connect/certs")
				.userInfoUri(backendBaseUri + "/protocol/openid-connect/userinfo")
				.userNameAttributeName("preferred_username")
				.clientName("Keycloak")
				.build();
		return new InMemoryClientRegistrationRepository(keycloak);
	}

	/**
	 * JWT decoder that fetches keys from the Compose-internal Keycloak address.
	 * No issuer-claim validation is added — acceptable for a local demo.
	 */
	@Bean
	JwtDecoder jwtDecoder() throws MalformedURLException {
		String jwkSetUri = backendBaseUri + "/protocol/openid-connect/certs";
		JWKSource<SecurityContext> jwkSource = new RemoteJWKSet<>(URI.create(jwkSetUri).toURL());
		return NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
	}

}
