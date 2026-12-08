package no.nav.dokarkiv.core.security;

import io.micrometer.core.instrument.MeterRegistry;
import no.nav.dokarkiv.core.consumer.azure.AzureAdGraphService;
import no.nav.dokarkiv.core.properties.DokarkivProperties;
import no.nav.security.token.support.core.configuration.MultiIssuerConfiguration;
import no.nav.security.token.support.core.context.TokenValidationContextHolder;
import no.nav.security.token.support.spring.api.EnableJwtTokenValidation;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotationAwareOrderComparator;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

import static org.springframework.core.Ordered.HIGHEST_PRECEDENCE;

@EnableJwtTokenValidation(ignore = {"org.springframework", "org.springdoc"})
@Configuration
public class RestWebMvcConfig implements WebMvcConfigurer {

	private final TokenValidationContextHolder tokenValidationContextHolder;
	private final MultiIssuerConfiguration multiIssuerConfiguration;
	private final AzureAdGraphService azureAdGraphService;
	private final MeterRegistry meterRegistry;
	private final DokarkivProperties dokarkivProperties;


	public RestWebMvcConfig(TokenValidationContextHolder tokenValidationContextHolder,
							MultiIssuerConfiguration multiIssuerConfiguration,
							AzureAdGraphService azureAdGraphService,
							DokarkivProperties dokarkivProperties,
							MeterRegistry meterRegistry) {
		this.tokenValidationContextHolder = tokenValidationContextHolder;
		this.multiIssuerConfiguration = multiIssuerConfiguration;
		this.azureAdGraphService = azureAdGraphService;
		this.meterRegistry = meterRegistry;
		this.dokarkivProperties = dokarkivProperties;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {

		registry.addInterceptor(new ClearMDCHandler())
				.addPathPatterns("/rest/**");

		registry.addInterceptor(new SporingHandlerInterceptor(tokenValidationContextHolder, multiIssuerConfiguration, meterRegistry, azureAdGraphService))
				.addPathPatterns("/rest/**");

		registry.addInterceptor(new JoarkVedlikeholdTokenClaimOnlyInterceptor(dokarkivProperties.getJoarkVedlikeholdGroupId()))
				.addPathPatterns(
						"/rest/journalpostapi/v1/dokumentInfo/*/bestillSletting",
						"/rest/journalpostapi/v1/dokumentInfo/*/skjermDokument",
						"/rest/journalpostapi/v1/dokumentInfo/*/opphevSkjermDokument",
						"/rest/journalpostapi/v1/dokumentInfo/*/sladdDokument",
						"/rest/journalpostapi/v1/dokumentInfo/*/opphevSladdDokument",
						"/rest/journalpostapi/v1/journalpost/*/feilregistrer/settUkjentBruker",
						"/rest/journalpostapi/v1/journalpost/*/feilregistrer/settStatusUtgår",
						"/rest/journalpostapi/v1/journalpost/*/oppdaterJournalstatus",
						"/rest/journalpostapi/v1/journalpost/*/splitt");

		registry.addInterceptor(new PopulateMDCHandler())
				.addPathPatterns("/rest/**");
	}

	@Override
	public void extendHandlerExceptionResolvers(List<HandlerExceptionResolver> resolvers) {
		LoggingExceptionResolver loggingExceptionResolver = new LoggingExceptionResolver();
		loggingExceptionResolver.setOrder(HIGHEST_PRECEDENCE + 1);
		resolvers.add(loggingExceptionResolver);
		AnnotationAwareOrderComparator.sort(resolvers);
	}
}
