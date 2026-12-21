package cd.immo.api.config;

import cd.immo.api.security.AuthRateLimitFilter;
import cd.immo.api.security.ErrorResponseWriter;
import cd.immo.api.security.JwtAccessDeniedHandler;
import cd.immo.api.security.JwtAuthenticationEntryPoint;
import cd.immo.api.security.JwtAuthenticationFilter;
import cd.immo.api.security.JwtService;
import cd.immo.api.security.RateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String[] PUBLIC_ENDPOINTS = {
            "/api/auth/**",
            "/v3/api-docs/**",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/account/delete",
            "/"
    };

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final JwtAuthenticationEntryPoint authenticationEntryPoint;
    private final JwtAccessDeniedHandler accessDeniedHandler;
    private final AuthenticationProvider authenticationProvider;
    private final ErrorResponseWriter errorWriter;
    private final AppProperties props;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // Le filtre JWT est instancié ici (et non déclaré comme @Component) pour éviter
        // qu'il soit aussi enregistré automatiquement dans la chaîne des servlets.
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(jwtService, userDetailsService);
        // Limite par adresse IP volontairement plus large que la limite par e-mail : plusieurs utilisateurs
        // mobiles partagent souvent la même adresse publique (NAT des opérateurs).
        AppProperties.RateLimit rl = props.rateLimitOrDefault();
        AuthRateLimitFilter rateLimitFilter = new AuthRateLimitFilter(
                RateLimiter.of(rl.maxAttempts() * 5, rl.windowSeconds() * 1000), errorWriter);

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.GET, "/files/**").permitAll()
                        // Les routes « privées » de /api/properties doivent précéder les routes publiques
                        .requestMatchers(HttpMethod.GET, "/api/properties/me", "/api/properties/moderation").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/properties", "/api/properties/*").permitAll()
                        .anyRequest().authenticated())
                .authenticationProvider(authenticationProvider)
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(jwtFilter, AuthRateLimitFilter.class);

        return http.build();
    }
}
