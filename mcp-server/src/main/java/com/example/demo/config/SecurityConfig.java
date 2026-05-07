package com.example.demo.config;

import com.example.demo.oauth.McpOAuthAuthenticationEntryPoint;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@Profile("!test")
public class SecurityConfig {

	/**
	 * MCP streamable HTTP: Bearer JWT only — never OAuth2 login redirects. MCP clients must receive
	 * {@code 401} + {@code WWW-Authenticate} (RFC 9728) so Cursor can open the authorization server in a browser.
	 */
	@Bean
	@Order(1)
	SecurityFilterChain mcpHttpSecurityFilterChain(
			HttpSecurity http, McpOAuthAuthenticationEntryPoint mcpOAuthAuthenticationEntryPoint) throws Exception {
		// Match the streamable HTTP endpoint for all methods (GET/POST/DELETE, session paths under /mcp/**).
		http.securityMatcher("/mcp/**")
				.csrf(csrf -> csrf.disable())
				.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
				.oauth2ResourceServer(oauth2 -> oauth2
						.jwt(Customizer.withDefaults())
						.authenticationEntryPoint(mcpOAuthAuthenticationEntryPoint));
		return http.build();
	}

	/** Browser OAuth2 login for humans ({@code /}, {@code /oauth}) and static metadata. */
	@Bean
	@Order(2)
	SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception {
		http.authorizeHttpRequests(auth -> auth
						.requestMatchers("/", "/oauth", "/oauth2/**", "/login/**", "/error", "/favicon.ico")
						.permitAll()
						.requestMatchers("/.well-known/oauth-protected-resource")
						.permitAll()
						.anyRequest()
						.authenticated())
				.oauth2Login(Customizer.withDefaults());
		return http.build();
	}
}
