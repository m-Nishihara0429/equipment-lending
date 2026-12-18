package io.github.mnishihara0429.equipmentlending.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * パスワード変更が必要なユーザー（初回ログイン・初期化後）は、変更が終わるまで
 * パスワード変更画面以外を使えないようにする（BR-21、U-01〜U-06 の注記）。
 *
 * フィルター：コントローラーに届く前に、すべてのリクエストを通る関所のような仕組み。
 */
public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

    /** パスワード変更が必要でも使える URL */
    private static final List<String> ALLOWED_PREFIXES =
            List.of("/password", "/logout", "/css/", "/js/", "/images/", "/error");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginUser loginUser
                && loginUser.isPasswordChangeRequired()
                && !isAllowed(request)) {
            response.sendRedirect(request.getContextPath() + "/password");
            return;
        }
        chain.doFilter(request, response);
    }

    private static boolean isAllowed(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return ALLOWED_PREFIXES.stream().anyMatch(path::startsWith);
    }
}
