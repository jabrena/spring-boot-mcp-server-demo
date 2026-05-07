package com.example.demo.oauth;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.oauth")
public class AppOAuthProperties {

	/**
	 * Canonical MCP resource URI (RFC 8707). Must match what MCP clients use as the {@code resource} indicator.
	 */
	private String mcpResourceUri = "http://localhost:8080/mcp";

	/**
	 * Absolute URL of this server's OAuth protected resource metadata (RFC 9728), referenced from {@code WWW-Authenticate}.
	 */
	private String protectedResourceMetadataUrl = "http://localhost:8080/.well-known/oauth-protected-resource";

	/**
	 * Authorization server issuer identifiers (RFC 8414). Use hostnames reachable from the MCP client / user browser.
	 */
	private List<String> authorizationServers = new ArrayList<>(List.of("http://localhost:8090/realms/demo"));

	public String getMcpResourceUri() {
		return mcpResourceUri;
	}

	public void setMcpResourceUri(String mcpResourceUri) {
		this.mcpResourceUri = mcpResourceUri;
	}

	public String getProtectedResourceMetadataUrl() {
		return protectedResourceMetadataUrl;
	}

	public void setProtectedResourceMetadataUrl(String protectedResourceMetadataUrl) {
		this.protectedResourceMetadataUrl = protectedResourceMetadataUrl;
	}

	public List<String> getAuthorizationServers() {
		return authorizationServers;
	}

	public void setAuthorizationServers(List<String> authorizationServers) {
		this.authorizationServers = authorizationServers;
	}
}
