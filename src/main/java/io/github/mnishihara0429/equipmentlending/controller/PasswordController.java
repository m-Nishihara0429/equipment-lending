package io.github.mnishihara0429.equipmentlending.controller;

import io.github.mnishihara0429.equipmentlending.security.LoginUser;
import io.github.mnishihara0429.equipmentlending.service.BusinessRuleException;
import io.github.mnishihara0429.equipmentlending.service.PasswordChangeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * パスワード変更（F-03、SC-02、U-05、U-06）。
 */
@Controller
public class PasswordController {

    private final PasswordChangeService passwordChangeService;
    private final UserDetailsService userDetailsService;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    public PasswordController(PasswordChangeService passwordChangeService, UserDetailsService userDetailsService) {
        this.passwordChangeService = passwordChangeService;
        this.userDetailsService = userDetailsService;
    }

    /** U-05：パスワード変更画面 */
    @GetMapping("/password")
    public String form(@ModelAttribute("form") PasswordChangeForm form) {
        return "password";
    }

    /** U-06：パスワードを変更する */
    @PostMapping("/password")
    public String change(@AuthenticationPrincipal LoginUser loginUser,
                         @Valid @ModelAttribute("form") PasswordChangeForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes,
                         HttpServletRequest request,
                         HttpServletResponse response) {
        // 未入力などがあれば、同じ画面にエラーを表示する（NF-22）
        if (bindingResult.hasErrors()) {
            return "password";
        }
        try {
            passwordChangeService.changePassword(loginUser.getId(),
                    form.getCurrentPassword(), form.getNewPassword(), form.getConfirmPassword());
        } catch (BusinessRuleException e) {
            if (e.getField() != null) {
                bindingResult.rejectValue(e.getField(), "business", e.getMessage());
            } else {
                bindingResult.reject("business", e.getMessage());
            }
            return "password";
        }

        // セッション内のログイン情報を最新にする（「パスワード変更が必要」の解除を反映）
        refreshLoginUser(loginUser.getEmail(), request, response);

        // PRG パターン：完了後はリダイレクトし、移動先の画面にメッセージを1回だけ表示する（U-P2）
        redirectAttributes.addFlashAttribute("message", "パスワードを変更しました");
        return "redirect:/";
    }

    private void refreshLoginUser(String email, HttpServletRequest request, HttpServletResponse response) {
        UserDetails refreshed = userDetailsService.loadUserByUsername(email);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                refreshed, null, refreshed.getAuthorities()));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
