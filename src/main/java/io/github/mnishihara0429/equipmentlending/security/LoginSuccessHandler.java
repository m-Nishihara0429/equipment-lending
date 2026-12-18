package io.github.mnishihara0429.equipmentlending.security;

import io.github.mnishihara0429.equipmentlending.service.LoginAttemptService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * ログイン成功時の処理：履歴を記録し（NF-63）、"/" へ移動する（U-03 で権限に応じて振り分け）。
 */
@Component
public class LoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final LoginAttemptService loginAttemptService;

    public LoginSuccessHandler(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
        setDefaultTargetUrl("/");
        setAlwaysUseDefaultTargetUrl(true);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        if (authentication.getPrincipal() instanceof LoginUser loginUser) {
            loginAttemptService.recordSuccess(loginUser.getId(), loginUser.getEmail(), request.getRemoteAddr());
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }
}
