package io.github.mnishihara0429.equipmentlending.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 管理者トップ。/admin/** は SecurityConfig で管理者だけに制限している（NF-03）。
 */
@Controller
public class AdminDashboardController {

    /** U-21：貸出状況一覧（SC-21）。※F-24 の実装までは仮の画面 */
    @GetMapping("/admin")
    public String dashboard() {
        return "admin/dashboard";
    }
}
