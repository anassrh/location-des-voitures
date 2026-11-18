package com.locationvoitures.config;

import com.locationvoitures.model.Role;
import com.locationvoitures.repository.UtilisateurRepository;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import java.util.List;
import java.util.Set;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contextRepository,
                                            CsrfTokenRepository csrfTokens,
                                            UtilisateurRepository utilisateurRepository) throws Exception {
        String[] catalogue = {"/api/categories", "/api/categories/**", "/api/vehicules", "/api/vehicules/**"};
        var administrateur = autoriserRoles(utilisateurRepository, Set.of(Role.ADMIN));
        var client = autoriserRoles(utilisateurRepository, Set.of(Role.CLIENT));
        var gestionnaire = autoriserRoles(utilisateurRepository, Set.of(Role.ADMIN, Role.AGENT));
        var accesRefuse = new AccessDeniedHandlerImpl();
        return http
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokens))
                .securityContext(context -> context.securityContextRepository(contextRepository))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(logout -> logout.logoutUrl("/api/auth/logout")
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .exceptionHandling(erreurs -> erreurs
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((request, response, exception) -> {
                            if (exception instanceof CsrfException) {
                                response.setHeader("X-CSRF-Refused", "true");
                            }
                            accesRefuse.handle(request, response, exception);
                        }))
                .authorizeHttpRequests(acces -> acces
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.GET, catalogue).permitAll()
                        .requestMatchers(HttpMethod.HEAD, catalogue).permitAll()
                        .requestMatchers("/api/vehicules", "/api/vehicules/**").access(gestionnaire)
                        .requestMatchers("/api/categories", "/api/categories/**").access(administrateur)
                        .requestMatchers(HttpMethod.GET, "/api/utilisateurs/me").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/utilisateurs/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/utilisateurs", "/api/utilisateurs/{id}")
                        .access(administrateur)
                        .requestMatchers(HttpMethod.PUT, "/api/utilisateurs/{id}/role").access(administrateur)
                        .requestMatchers(HttpMethod.POST, "/api/reservations").access(client)
                        .requestMatchers(HttpMethod.GET, "/api/reservations/me").access(client)
                        .requestMatchers(HttpMethod.PUT, "/api/reservations/{id}/annuler").access(client)
                        .requestMatchers(HttpMethod.GET, "/api/reservations").access(gestionnaire)
                        .requestMatchers(HttpMethod.PUT, "/api/reservations/{id}/statut").access(gestionnaire)
                        .anyRequest().denyAll())
                .build();
    }

    private AuthorizationManager<RequestAuthorizationContext> autoriserRoles(
            UtilisateurRepository utilisateurs, Set<Role> roles) {
        return (authentification, contexte) -> {
            var session = authentification.get();
            boolean autorise = session != null && session.isAuthenticated()
                    && !(session instanceof AnonymousAuthenticationToken)
                    && utilisateurs.findByEmail(session.getName())
                            .filter(utilisateur -> roles.contains(utilisateur.getRole())).isPresent();
            return new AuthorizationDecision(autorise);
        };
    }

    @Bean
    UserDetailsService userDetailsService(UtilisateurRepository utilisateurRepository) {
        return email -> utilisateurRepository.findByEmail(email)
                .map(utilisateur -> User.withUsername(utilisateur.getEmail())
                        .password(utilisateur.getMotDePasseHash())
                        .roles(utilisateur.getRole().name())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur introuvable."));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService utilisateurs, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(utilisateurs);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        return CookieCsrfTokenRepository.withHttpOnlyFalse();
    }

    @Bean
    SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokens) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrfTokens)));
    }
}
