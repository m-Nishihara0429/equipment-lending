package io.github.mnishihara0429.equipmentlending.security;

import io.github.mnishihara0429.equipmentlending.service.LoginAttemptService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

/**
 * ログイン失敗時の処理：失敗回数を数えて履歴を記録し（NF-07、NF-63）、ログイン画面に戻す。
 * ロック中なら /login?locked、それ以外は理由を区別せず /login?error（NF-07）。
 */
@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    private final LoginAttemptService loginAttemptService;
    private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

    public LoginFailureHandler(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        boolean locked = loginAttemptService.recordFailure(
                request.getParameter("email"), exception, request.getRemoteAddr());
        redirectStrategy.sendRedirect(request, response, locked ? "/login?locked" : "/login?error");
    }
}
