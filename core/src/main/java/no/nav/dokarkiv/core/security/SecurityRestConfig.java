package no.nav.dokarkiv.core.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

/**
 * Vi bruker spring-security for standard filtre.
 * token-support tar seg av autorisasjon til rest-tjenester.
 * Ellers er det custom interceptorer som tar for seg av autorisasjon. Se {@link RestWebMvcConfig}
 *
 * @see no.nav.dokarkiv.core.security
 */
@Configuration
@EnableWebSecurity
public class SecurityRestConfig {

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {
		// Appen er tilstandsløs og får ingen http sessions fra nettleser til bruker.
		httpSecurity.csrf(AbstractHttpConfigurer::disable);
		// Disse endepunktene er beskyttet av token-support @Protected
		// Se JwtTokenValidationFilter
		httpSecurity.authorizeHttpRequests(authorizationManagerRequestMatcherRegistry ->
				authorizationManagerRequestMatcherRegistry.anyRequest().permitAll()
		);
		httpSecurity.sessionManagement(configurer ->
				configurer.sessionCreationPolicy(STATELESS));
		return httpSecurity.build();
	}
}