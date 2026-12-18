package io.github.mnishihara0429.equipmentlending.controller;

import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import io.github.mnishihara0429.equipmentlending.mapper.CategoryMapper;
import io.github.mnishihara0429.equipmentlending.security.LoginUser;
import io.github.mnishihara0429.equipmentlending.service.BusinessRuleException;
import io.github.mnishihara0429.equipmentlending.service.EquipmentService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 備品管理（F-26）。/admin/** なので管理者だけが使える（NF-03）。
 */
@Controller
@RequestMapping("/admin/equipment")
public class AdminEquipmentController {

    private final EquipmentService equipmentService;
    private final CategoryMapper categoryMapper;

    public AdminEquipmentController(EquipmentService equipmentService, CategoryMapper categoryMapper) {
        this.equipmentService = equipmentService;
        this.categoryMapper = categoryMapper;
    }

    /** U-31：備品管理一覧（SC-26）。条件：keyword、categoryId、status */
    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Long categoryId,
                       @RequestParam(required = false) EquipmentStatus status,
                       Model model) {
        model.addAttribute("equipmentList", equipmentService.search(keyword, categoryId, status));
        model.addAttribute("keyword", keyword);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("status", status);
        model.addAttribute("categories", categoryMapper.findAll());
        model.addAttribute("statuses", EquipmentStatus.values());
        return "admin/equipment/list";
    }

    /** U-32：備品の登録画面（SC-27） */
    @GetMapping("/new")
    public String newForm(@ModelAttribute("form") EquipmentForm form, Model model) {
        addFormChoices(model);
        return "admin/equipment/form";
    }

    /** U-33：備品を登録する */
    @PostMapping
    public String create(@AuthenticationPrincipal LoginUser loginUser,
                         @Valid @ModelAttribute("form") EquipmentForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (!bindingResult.hasErrors()) {
            try {
                equipmentService.register(form.getAssetNumber(), form.getName(), form.getCategoryId(),
                        form.getStatus(), form.getNote(), loginUser.getId());
                redirectAttributes.addFlashAttribute("message", "備品を登録しました");
                return "redirect:/admin/equipment";
            } catch (BusinessRuleException e) {
                bindingResult.rejectValue(e.getField(), "business", e.getMessage());
            }
        }
        addFormChoices(model);
        return "admin/equipment/form";
    }

    /** 登録画面の選択肢（カテゴリ・状態）。状態は BR-24 により廃棄を除く */
    private void addFormChoices(Model model) {
        model.addAttribute("categories", categoryMapper.findAll());
        model.addAttribute("statuses", EquipmentStatus.registrable());
    }
}
