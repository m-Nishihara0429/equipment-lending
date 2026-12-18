package io.github.mnishihara0429.equipmentlending.controller;

import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import io.github.mnishihara0429.equipmentlending.mapper.CategoryMapper;
import io.github.mnishihara0429.equipmentlending.security.LoginUser;
import io.github.mnishihara0429.equipmentlending.service.BusinessRuleException;
import io.github.mnishihara0429.equipmentlending.service.ConcurrentUpdateException;
import io.github.mnishihara0429.equipmentlending.service.EquipmentEditView;
import io.github.mnishihara0429.equipmentlending.service.EquipmentService;
import io.github.mnishihara0429.equipmentlending.service.EquipmentUpdateResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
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
        addCreateAttributes(model);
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
        addCreateAttributes(model);
        return "admin/equipment/form";
    }

    /** U-34：備品の編集画面と変更履歴（SC-27、NF-62）。存在しない id は 404 */
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable long id, Model model) {
        EquipmentEditView view = equipmentService.getEditView(id);
        model.addAttribute("form", EquipmentForm.from(view.equipment()));
        addEditAttributes(view, model);
        return "admin/equipment/form";
    }

    /** U-35：備品を更新する。成功・失敗どちらも編集画面（U-34）に戻る */
    @PostMapping("/{id}")
    public String update(@PathVariable long id,
                         @AuthenticationPrincipal LoginUser loginUser,
                         @Valid @ModelAttribute("form") EquipmentForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (form.getVersion() == null) {
            // 隠し項目の version は画面から必ず送られる。ない場合は不正なリクエスト
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (!bindingResult.hasErrors()) {
            try {
                EquipmentUpdateResult result = equipmentService.update(id, form.getVersion(),
                        form.getAssetNumber(), form.getName(), form.getCategoryId(), form.getStatus(),
                        form.getNote(), loginUser.getId());
                redirectAttributes.addFlashAttribute("message",
                        result.changed() ? "備品を更新しました" : "変更された項目はありませんでした");
                if (result.needsContact()) {
                    // BR-22：申請中・承認済の申請があれば、申請者への連絡を促す（目立つ表示にする）
                    redirectAttributes.addFlashAttribute("warningMessage",
                            "この備品には申請中・承認済の申請が " + result.pendingRequestCount()
                                    + " 件あります。申請者に連絡してください（申請を取り消せるのは申請者本人だけです）");
                }
                return "redirect:/admin/equipment/" + id + "/edit";
            } catch (ConcurrentUpdateException e) {
                // 楽観ロック：最新の内容を表示し直して、もう一度入力してもらう（NF-32）
                redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
                return "redirect:/admin/equipment/" + id + "/edit";
            } catch (BusinessRuleException e) {
                bindingResult.rejectValue(e.getField(), "business", e.getMessage());
            }
        }
        addEditAttributes(equipmentService.getEditView(id), model);
        return "admin/equipment/form";
    }

    /** 登録画面の選択肢（カテゴリ・状態）。状態は BR-24 により廃棄を除く */
    private void addCreateAttributes(Model model) {
        model.addAttribute("categories", categoryMapper.findAll());
        model.addAttribute("statuses", EquipmentStatus.registrable());
    }

    /** 編集画面の表示内容。状態はすべて選べる（廃棄から戻すことも可。BR-22） */
    private void addEditAttributes(EquipmentEditView view, Model model) {
        model.addAttribute("categories", categoryMapper.findAll());
        model.addAttribute("statuses", EquipmentStatus.values());
        model.addAttribute("edit", view);
    }
}
