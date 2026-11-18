package com.locationvoitures.controller;

import com.locationvoitures.service.AuthService;
import com.locationvoitures.service.AuthService.Compte;
import com.locationvoitures.service.AuthService.Connexion;
import com.locationvoitures.service.AuthService.ConnexionAuthentifiee;
import com.locationvoitures.service.AuthService.Inscription;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final SecurityContextRepository contextRepository;
    private final SessionAuthenticationStrategy sessionStrategy;

    public AuthController(AuthService authService, SecurityContextRepository contextRepository,
                          SessionAuthenticationStrategy sessionStrategy) {
        this.authService = authService;
        this.contextRepository = contextRepository;
        this.sessionStrategy = sessionStrategy;
    }

    @PostMapping("/register")
    public ResponseEntity<Compte> inscrire(@Valid @RequestBody Inscription inscription) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.inscrire(inscription));
    }

    @GetMapping("/csrf")
    public ResponseEntity<Void> initialiserCsrf(CsrfToken jeton) {
        jeton.getToken();
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login")
    public Compte connecter(@Valid @RequestBody Connexion connexion, HttpServletRequest request,
                            HttpServletResponse response) {
        ConnexionAuthentifiee resultat = authService.connecter(connexion);
        sessionStrategy.onAuthentication(resultat.authentication(), request, response);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(resultat.authentication());
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
        return resultat.compte();
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail identifiantsIncorrects() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Identifiants incorrects.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail emailDejaUtilise() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Cet email est déjà utilisé.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail inscriptionInvalide(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
