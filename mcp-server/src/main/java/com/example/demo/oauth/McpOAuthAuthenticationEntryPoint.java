package com.example.demo.oauth;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * MCP authorization (HTTP transport): unauthenticated requests must receive HTTP 401 with a {@code WWW-Authenticate}
 * header pointing at OAuth protected resource metadata (RFC 9728), so clients can discover the authorization server
 * and drive the browser consent/login flow.
 */
@Component
public class McpOAuthAuthenticationEntryPoint implements AuthenticationEntryPoint {

	private final AppOAuthProperties properties;

	public McpOAuthAuthenticationEntryPoint(AppOAuthProperties properties) {
		this.properties = properties;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
			throws IOException {
		response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
		response.setHeader(HttpHeaders.WWW_AUTHENTICATE, bearerResourceMetadata(properties.getProtectedResourceMetadataUrl()));
	}

	private static String bearerResourceMetadata(String metadataUrl) {
		return "Bearer resource_metadata=\"" + escapeQuotedString(metadataUrl) + "\"";
	}

	private static String escapeQuotedString(String value) {
		return value.replace("\\", "\\\\").replace("\"", "\\\"");
	}
}
