package io.github.mnishihara0429.equipmentlending.controller;

import io.github.mnishihara0429.equipmentlending.security.LoginUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * ログイン画面の表示と、ログイン後の振り分け。
 * ログインの処理（POST /login）とログアウト（POST /logout）は Spring Security が行う。
 */
@Controller
public class LoginController {

    /** U-01：ログイン画面（SC-01） */
    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /** U-03：権限に応じて最初の画面へ振り分ける（D-2） */
    @GetMapping("/")
    public String home(@AuthenticationPrincipal LoginUser loginUser) {
        return loginUser.isAdmin() ? "redirect:/admin" : "redirect:/equipment";
    }
}
