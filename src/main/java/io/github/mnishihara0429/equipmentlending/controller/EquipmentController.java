package io.github.mnishihara0429.equipmentlending.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 社員向けの備品画面。
 */
@Controller
public class EquipmentController {

    /** U-11：備品一覧・検索（SC-11）。※F-11 の実装までは仮の画面 */
    @GetMapping("/equipment")
    public String list() {
        return "equipment/list";
    }
}
