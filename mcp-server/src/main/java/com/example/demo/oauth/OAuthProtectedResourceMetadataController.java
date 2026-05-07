package com.example.demo.oauth;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OAuthProtectedResourceMetadataController {

	private final AppOAuthProperties properties;

	public OAuthProtectedResourceMetadataController(AppOAuthProperties properties) {
		this.properties = properties;
	}

	@GetMapping(path = "/.well-known/oauth-protected-resource", produces = MediaType.APPLICATION_JSON_VALUE)
	public Map<String, Object> protectedResourceMetadata() {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("resource", properties.getMcpResourceUri());
		body.put("authorization_servers", properties.getAuthorizationServers());
		body.put("bearer_methods_supported", List.of("header"));
		return body;
	}
}
