package com.bbt.ecom.Invoxa;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import com.zaxxer.hikari.HikariDataSource;

import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
class DatabaseUrlConfiguration {
	@Bean
	@ConfigurationProperties("spring.datasource.hikari")
	HikariDataSource dataSource(DataSourceProperties properties, Environment environment) {
		var builder = properties.initializeDataSourceBuilder();
		String renderUrl = environment.getProperty("DATABASE_URL");
		if (renderUrl != null && !renderUrl.isBlank()
				&& environment.getProperty("SPRING_DATASOURCE_URL") == null) {
			DatabaseCredentials credentials = parseDatabaseUrl(renderUrl);
			builder.url(credentials.jdbcUrl()).username(credentials.username()).password(credentials.password());
		}
		return builder.type(HikariDataSource.class).build();
	}

	private DatabaseCredentials parseDatabaseUrl(String rawUrl) {
		URI uri = URI.create(rawUrl.replaceFirst("^postgres://", "postgresql://"));
		if (!"postgresql".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
			throw new IllegalArgumentException("DATABASE_URL must be a PostgreSQL connection URL");
		}
		String[] userInfo = uri.getRawUserInfo() == null ? new String[0] : uri.getRawUserInfo().split(":", 2);
		if (userInfo.length != 2) {
			throw new IllegalArgumentException("DATABASE_URL must include a username and password");
		}
		String jdbcUrl = "jdbc:postgresql://" + uri.getRawAuthority().substring(uri.getRawAuthority().indexOf('@') + 1)
				+ uri.getRawPath();
		if (uri.getRawQuery() != null) {
			jdbcUrl += "?" + uri.getRawQuery();
		}
		return new DatabaseCredentials(jdbcUrl, decode(userInfo[0]), decode(userInfo[1]));
	}

	private String decode(String value) {
		return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
	}

	private record DatabaseCredentials(String jdbcUrl, String username, String password) {
	}
}
