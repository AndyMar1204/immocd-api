package cd.immo.api.controller;

import cd.immo.api.dto.AuthResponse;
import cd.immo.api.dto.GoogleLoginRequest;
import cd.immo.api.dto.LoginRequest;
import cd.immo.api.dto.RefreshTokenRequest;
import cd.immo.api.dto.RegisterRequest;
import cd.immo.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentification", description = "Inscription, connexion, renouvellement et fin de session (endpoints publics, "
        + "limités en nombre de tentatives : 429 TOO_MANY_REQUESTS + en-tête Retry-After)")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un compte",
            description = "Inscription publique. Rôles autorisés : AGENCY_OWNER, AGENT, PROPERTY_OWNER, BUYER, TENANT. "
                    + "Le rôle ADMIN ne peut pas être demandé ici. Retourne directement les jetons.")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Se connecter",
            description = "Retourne un jeton d'accès (15 min par défaut) et un refresh token (30 jours). "
                    + "Après plusieurs échecs sur un même e-mail, la connexion est temporairement bloquée (429).")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/google")
    @Operation(summary = "Se connecter avec Google",
            description = "Vérifie l'ID Token Google puis retourne les jetons Immo CD. Le compte est créé à la première "
                    + "connexion : si user.profileCompleted vaut false, appeler ensuite PUT /api/users/me/complete-profile.")
    public AuthResponse google(@Valid @RequestBody GoogleLoginRequest request) {
        return authService.loginWithGoogle(request);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renouveler la session",
            description = "Échange un refresh token valide contre une nouvelle paire de jetons. L'ancien refresh token "
                    + "devient inutilisable ; le présenter à nouveau révoque toutes les sessions du compte. "
                    + "401 REFRESH_TOKEN_INVALID : l'utilisateur doit se reconnecter.")
    public AuthResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Se déconnecter", description = "Révoque le refresh token fourni. Toujours 204, même si le jeton est inconnu.")
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
    }
}
