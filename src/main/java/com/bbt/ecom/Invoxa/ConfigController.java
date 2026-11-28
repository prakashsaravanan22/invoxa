package com.bbt.ecom.Invoxa;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/config")
class ConfigController {
	private final AppProperties properties;

	ConfigController(AppProperties properties) {
		this.properties = properties;
	}

	@GetMapping
	PublicConfigView config() {
		return properties.publicConfig();
	}
}
