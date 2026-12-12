package cd.immo.api.service;

import cd.immo.api.dto.AuthResponse;
import cd.immo.api.dto.LoginRequest;
import cd.immo.api.dto.RegisterRequest;
import cd.immo.api.entity.User;
import cd.immo.api.exception.ApiException;
import cd.immo.api.exception.TooManyRequestsException;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.security.JwtService;
import cd.immo.api.security.RateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.OptionalLong;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final RateLimiter rateLimiter;
    private final EntityMapper mapper;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        User user = userService.createUser(request, false);
        return issueTokens(user);
    }

    /**
     * Connexion. Les échecs sont comptés par e-mail : au-delà de la limite, la connexion à ce compte est
     * bloquée pour la durée de la fenêtre, même depuis des adresses IP différentes.
     */
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        String failureKey = "login-failures:" + email;
        OptionalLong blocked = rateLimiter.check(failureKey);
        if (blocked.isPresent()) {
            throw new TooManyRequestsException(blocked.getAsLong());
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password()));
            rateLimiter.reset(failureKey);
            return issueTokens((User) authentication.getPrincipal());
        } catch (BadCredentialsException e) {
            rateLimiter.tryAcquire(failureKey);
            throw e;
        }
    }

    /** Échange un refresh token contre une nouvelle paire de jetons (rotation). */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse refresh(String refreshToken) {
        User user = refreshTokenService.consume(refreshToken);
        return issueTokens(user);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    /** Émet un jeton d'accès et un refresh token pour cet utilisateur. */
    @Transactional
    public AuthResponse issueTokens(User user) {
        return new AuthResponse(jwtService.generateToken(user), TOKEN_TYPE, jwtService.getExpirationSeconds(),
                mapper.toUserResponse(user), refreshTokenService.issue(user), refreshTokenService.getExpirationSeconds());
    }
}
