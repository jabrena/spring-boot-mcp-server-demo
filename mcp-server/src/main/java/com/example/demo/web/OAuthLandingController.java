package com.example.demo.web;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.view.RedirectView;

@RestController
public class OAuthLandingController {

	@GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
	public String home() {
		return """
				<!DOCTYPE html>
				<html lang="en">
				<head><meta charset="UTF-8"><title>MCP server sign-in</title></head>
				<body>
				<h1>Weather MCP server</h1>
				<p><a href="/oauth">Sign in with Keycloak</a> (browser OAuth2)</p>
				<p>MCP clients must send <code>Authorization: Bearer &lt;access_token&gt;</code> to <code>/mcp</code>.</p>
				</body>
				</html>
				""";
	}

	@GetMapping("/oauth")
	public RedirectView oauthEntry() {
		return new RedirectView("/oauth2/authorization/keycloak");
	}
}
