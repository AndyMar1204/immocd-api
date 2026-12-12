package cd.immo.api.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** 401 : requête non authentifiée, jeton absent, invalide ou expiré. */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ErrorResponseWriter errorWriter;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        String code = (String) request.getAttribute(JwtAuthenticationFilter.JWT_ERROR_CODE);
        String message = (String) request.getAttribute(JwtAuthenticationFilter.JWT_ERROR_MESSAGE);
        errorWriter.write(request, response, HttpStatus.UNAUTHORIZED,
                code != null ? code : "UNAUTHORIZED",
                message != null ? message : "Authentification requise : fournissez un jeton JWT valide.");
    }
}
