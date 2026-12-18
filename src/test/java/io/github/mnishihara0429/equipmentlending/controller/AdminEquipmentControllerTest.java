package io.github.mnishihara0429.equipmentlending.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.mnishihara0429.equipmentlending.domain.Equipment;
import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import io.github.mnishihara0429.equipmentlending.security.LoginUser;
import io.github.mnishihara0429.equipmentlending.service.BusinessRuleException;
import io.github.mnishihara0429.equipmentlending.service.ChangeHistoryView;
import io.github.mnishihara0429.equipmentlending.service.ConcurrentUpdateException;
import io.github.mnishihara0429.equipmentlending.service.EquipmentEditView;
import io.github.mnishihara0429.equipmentlending.service.EquipmentService;
import io.github.mnishihara0429.equipmentlending.service.EquipmentUpdateResult;
import io.github.mnishihara0429.equipmentlending.service.NotFoundException;
import jakarta.servlet.RequestDispatcher;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 備品管理画面のテスト（F-26、NF-03）。EquipmentService は偽物（モック）に差し替える。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminEquipmentControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    EquipmentService equipmentService;

    private static LoginUser loginUser(Role role) {
        User user = new User();
        user.setId(role == Role.ADMIN ? 1L : 5L);
        user.setEmail("user@example.com");
        user.setName("利用者");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setEnabled(true);
        user.setPasswordChangeRequired(false);
        return new LoginUser(user);
    }

    @Test
    @DisplayName("社員は備品管理を開けない（403。NF-03）")
    void employeeForbidden() throws Exception {
        mockMvc.perform(get("/admin/equipment").with(user(loginUser(Role.EMPLOYEE))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/equipment").with(user(loginUser(Role.EMPLOYEE))).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("管理者は一覧を開け、検索条件がサービスに渡り、結果が表示される（U-31）")
    void listForAdmin() throws Exception {
        Equipment e = new Equipment();
        e.setAssetNumber("PC-0001");
        e.setName("<b>ThinkPad</b>");
        e.setCategoryName("ノートPC");
        e.setStatus(EquipmentStatus.IN_REPAIR);
        given(equipmentService.search("pc", 1L, EquipmentStatus.IN_REPAIR)).willReturn(List.of(e));

        mockMvc.perform(get("/admin/equipment").with(user(loginUser(Role.ADMIN)))
                        .param("keyword", "pc").param("categoryId", "1").param("status", "IN_REPAIR"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PC-0001")))
                .andExpect(content().string(containsString("修理中")))
                // 名称に含まれる HTML タグはエスケープされて表示される（NF-05）
                .andExpect(content().string(containsString("&lt;b&gt;ThinkPad&lt;/b&gt;")));
    }

    @Test
    @DisplayName("管理者は登録画面を開ける。状態の選択肢に「廃棄」は出ない（U-32、BR-24）")
    void newForm() throws Exception {
        mockMvc.perform(get("/admin/equipment/new").with(user(loginUser(Role.ADMIN))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("備品登録")))
                .andExpect(content().string(containsString("value=\"IN_REPAIR\"")))
                .andExpect(content().string(not(containsString("value=\"DISPOSED\""))))
                // 利用者向けの文に要件の番号を出さない
                .andExpect(content().string(containsString("廃棄済みの備品は登録できません。")))
                .andExpect(content().string(not(containsString("（BR-24）"))));
    }

    @Test
    @DisplayName("一覧の検索条件には「廃棄」も出る（廃棄済みの備品も探せる）")
    void listHasAllStatuses() throws Exception {
        mockMvc.perform(get("/admin/equipment").with(user(loginUser(Role.ADMIN))))
                .andExpect(content().string(containsString("value=\"DISPOSED\"")));
    }

    @Test
    @DisplayName("正しく入力すると登録し、一覧へリダイレクトして完了メッセージを渡す（U-33）")
    void createSuccess() throws Exception {
        mockMvc.perform(post("/admin/equipment").with(user(loginUser(Role.ADMIN))).with(csrf())
                        .param("assetNumber", "pc-0001")
                        .param("name", "ThinkPad")
                        .param("categoryId", "1")
                        .param("status", "AVAILABLE")
                        .param("note", ""))
                .andExpect(redirectedUrl("/admin/equipment"))
                .andExpect(flash().attribute("message", "備品を登録しました"));

        verify(equipmentService).register("pc-0001", "ThinkPad", 1L, EquipmentStatus.AVAILABLE, "", 1L);
    }

    @Test
    @DisplayName("資産番号に使えない文字や未入力があると、同じ画面にエラーを表示し登録しない（BR-23、NF-22）")
    void createInvalid() throws Exception {
        mockMvc.perform(post("/admin/equipment").with(user(loginUser(Role.ADMIN))).with(csrf())
                        .param("assetNumber", "PC_0001")
                        .param("name", "")
                        .param("categoryId", "1")
                        .param("status", "AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("資産番号は英字・数字・ハイフンで入力してください")))
                .andExpect(content().string(containsString("名称を入力してください")));

        verify(equipmentService, never()).register(anyString(), anyString(), anyLong(), any(), any(), anyLong());
    }

    @Test
    @DisplayName("資産番号がハイフンだけならエラー。未入力なら「入力してください」だけを出す（BR-23）")
    void assetNumberHyphenOnlyAndBlank() throws Exception {
        mockMvc.perform(post("/admin/equipment").with(user(loginUser(Role.ADMIN))).with(csrf())
                        .param("assetNumber", "---")
                        .param("name", "ThinkPad")
                        .param("categoryId", "1")
                        .param("status", "AVAILABLE"))
                .andExpect(content().string(containsString("ハイフンだけは不可")));

        mockMvc.perform(post("/admin/equipment").with(user(loginUser(Role.ADMIN))).with(csrf())
                        .param("assetNumber", "")
                        .param("name", "ThinkPad")
                        .param("categoryId", "1")
                        .param("status", "AVAILABLE"))
                .andExpect(content().string(containsString("資産番号を入力してください")))
                .andExpect(content().string(not(containsString("ハイフンだけは不可"))));

        verify(equipmentService, never()).register(anyString(), anyString(), anyLong(), any(), any(), anyLong());
    }

    @Test
    @DisplayName("送信データを書き換えて選択肢にない値を送ると、日本語のメッセージを表示する（NF-22）")
    void typeMismatchMessage() throws Exception {
        mockMvc.perform(post("/admin/equipment").with(user(loginUser(Role.ADMIN))).with(csrf())
                        .param("assetNumber", "PC-0001")
                        .param("name", "ThinkPad")
                        .param("categoryId", "abc")
                        .param("status", "FOO"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("カテゴリを選択肢から選んでください")))
                .andExpect(content().string(containsString("状態を選択肢から選んでください")))
                .andExpect(content().string(not(containsString("Failed to convert"))));
    }

    @Test
    @DisplayName("一覧の検索条件に不正な値があると 400 になる")
    void listInvalidParam() throws Exception {
        mockMvc.perform(get("/admin/equipment").with(user(loginUser(Role.ADMIN))).param("status", "FOO"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("共通のエラー画面は、内部の情報を出さずに案内とエラーコードを表示する")
    void commonErrorPage() throws Exception {
        // MockMvc はエラー画面への転送をしないため、エラー画面（/error）を直接呼び、400 が起きた状態を再現する
        // ブラウザと同じく HTML を求める（指定しないと JSON で返される）
        mockMvc.perform(get("/error").with(user(loginUser(Role.ADMIN))).accept(MediaType.TEXT_HTML)
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 400)
                        .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/admin/equipment")
                        .requestAttr(RequestDispatcher.ERROR_MESSAGE, "secret-detail"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("リクエストの内容が正しくない")))
                .andExpect(content().string(containsString("エラーコード：400")))
                .andExpect(content().string(not(containsString("secret-detail"))));
    }

    // ---- 編集（U-34・U-35） ----

    private static EquipmentEditView editView(boolean lent, int pendingCount) {
        Equipment e = new Equipment();
        e.setId(50L);
        e.setAssetNumber("PC-0050");
        e.setName("編集する備品");
        e.setCategoryId(1L);
        e.setCategoryName("ノートPC");
        e.setStatus(EquipmentStatus.AVAILABLE);
        e.setVersion(7);
        List<ChangeHistoryView> histories = List.of(
                new ChangeHistoryView(LocalDateTime.of(2026, 12, 18, 10, 30), "情シス 管理者1", "変更", "状態", "利用可能", "修理中"),
                new ChangeHistoryView(LocalDateTime.of(2026, 12, 17, 9, 0), "システム", "登録", null, null, null));
        return new EquipmentEditView(e, lent, pendingCount, histories);
    }

    @Test
    @DisplayName("編集画面に現在の値・version・変更履歴が表示され、状態は廃棄も選べる（U-34、NF-62、BR-22）")
    void editForm() throws Exception {
        given(equipmentService.getEditView(50L)).willReturn(editView(false, 0));

        mockMvc.perform(get("/admin/equipment/50/edit").with(user(loginUser(Role.ADMIN))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("備品編集")))
                .andExpect(content().string(containsString("value=\"PC-0050\"")))
                .andExpect(content().string(containsString("name=\"version\" value=\"7\"")))
                .andExpect(content().string(containsString("action=\"/admin/equipment/50\"")))
                .andExpect(content().string(containsString("value=\"DISPOSED\"")))
                .andExpect(content().string(containsString("2026/12/18 10:30")))
                .andExpect(content().string(containsString("情シス 管理者1")))
                .andExpect(content().string(not(containsString("申請者に連絡"))))
                .andExpect(content().string(not(containsString("貸出中のため"))))
                .andExpect(content().string(not(containsString("disabled"))));
    }

    @Test
    @DisplayName("申請中・承認済の申請や貸出中があれば、編集画面を開いた時点で案内する（BR-22）")
    void editFormNotices() throws Exception {
        given(equipmentService.getEditView(50L)).willReturn(editView(true, 2));

        mockMvc.perform(get("/admin/equipment/50/edit").with(user(loginUser(Role.ADMIN))))
                .andExpect(content().string(containsString("申請中・承認済の申請が 2 件あります")))
                .andExpect(content().string(containsString("貸出中のため")))
                // 貸出中なので「修理中」「廃棄」は選べない。現在の「利用可能」は選べる
                .andExpect(content().string(containsString("value=\"IN_REPAIR\" disabled=\"disabled\"")))
                .andExpect(content().string(containsString("value=\"DISPOSED\" disabled=\"disabled\"")))
                .andExpect(content().string(not(containsString("value=\"AVAILABLE\" disabled"))));
    }

    @Test
    @DisplayName("貸出中でも、現在の状態（修理中）は選べるまま残す（BR-22）")
    void editFormLentKeepsCurrentStatus() throws Exception {
        EquipmentEditView view = editView(true, 0);
        view.equipment().setStatus(EquipmentStatus.IN_REPAIR);
        given(equipmentService.getEditView(50L)).willReturn(view);

        mockMvc.perform(get("/admin/equipment/50/edit").with(user(loginUser(Role.ADMIN))))
                .andExpect(content().string(not(containsString("value=\"IN_REPAIR\" disabled"))))
                .andExpect(content().string(containsString("value=\"DISPOSED\" disabled=\"disabled\"")));
    }

    @Test
    @DisplayName("更新時の入力エラーは、項目の下に表示し、変更履歴・案内も表示したまま、更新処理は呼ばない（NF-22）")
    void updateInvalid() throws Exception {
        given(equipmentService.getEditView(50L)).willReturn(editView(false, 2));

        mockMvc.perform(post("/admin/equipment/50").with(user(loginUser(Role.ADMIN))).with(csrf())
                        .param("version", "7")
                        .param("assetNumber", "---")
                        .param("name", "")
                        .param("categoryId", "1")
                        .param("status", "AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ハイフンだけは不可")))
                .andExpect(content().string(containsString("名称を入力してください")))
                .andExpect(content().string(containsString("情シス 管理者1")))
                .andExpect(content().string(containsString("申請中・承認済の申請が 2 件あります")))
                // 送られてきた version を隠し項目に残す（DB の最新に置き換えない）
                .andExpect(content().string(containsString("name=\"version\" value=\"7\"")));

        verify(equipmentService, never()).update(anyLong(), anyInt(), any(), any(), anyLong(), any(), any(), anyLong());
    }

    @Test
    @DisplayName("存在しない備品の編集画面は 404")
    void editFormNotFound() throws Exception {
        given(equipmentService.getEditView(999L)).willThrow(new NotFoundException("なし"));

        mockMvc.perform(get("/admin/equipment/999/edit").with(user(loginUser(Role.ADMIN))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("社員は編集画面を開けず、更新もできない（NF-03）")
    void editForbiddenForEmployee() throws Exception {
        mockMvc.perform(get("/admin/equipment/50/edit").with(user(loginUser(Role.EMPLOYEE))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/equipment/50").with(user(loginUser(Role.EMPLOYEE))).with(csrf()))
                .andExpect(status().isForbidden());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder updateRequest() {
        return post("/admin/equipment/50").with(user(loginUser(Role.ADMIN))).with(csrf())
                .param("version", "7")
                .param("assetNumber", "PC-0050")
                .param("name", "名前を変更")
                .param("categoryId", "1")
                .param("status", "IN_REPAIR")
                .param("note", "");
    }

    @Test
    @DisplayName("更新に成功すると、編集画面へリダイレクトして完了メッセージを渡す（U-35）")
    void updateSuccess() throws Exception {
        given(equipmentService.update(50L, 7, "PC-0050", "名前を変更", 1L, EquipmentStatus.IN_REPAIR, "", 1L))
                .willReturn(new EquipmentUpdateResult(true, true, 0));

        mockMvc.perform(updateRequest())
                .andExpect(redirectedUrl("/admin/equipment/50/edit"))
                .andExpect(flash().attribute("message", "備品を更新しました"))
                .andExpect(flash().attributeCount(1));
    }

    @Test
    @DisplayName("申請中・承認済の申請がある備品を修理中にしたら、保存後に件数と連絡のお願いを表示する（BR-22）")
    void updateNeedsContact() throws Exception {
        given(equipmentService.update(anyLong(), anyInt(), anyString(), anyString(), anyLong(), any(), any(), anyLong()))
                .willReturn(new EquipmentUpdateResult(true, true, 3));

        mockMvc.perform(updateRequest())
                .andExpect(flash().attribute("warningMessage", containsString("申請中・承認済の申請が 3 件あります")));
    }

    @Test
    @DisplayName("変更がなければ、その旨を表示する")
    void updateNoChange() throws Exception {
        given(equipmentService.update(anyLong(), anyInt(), anyString(), anyString(), anyLong(), any(), any(), anyLong()))
                .willReturn(new EquipmentUpdateResult(false, false, 0));

        mockMvc.perform(updateRequest())
                .andExpect(flash().attribute("message", "変更された項目はありませんでした"));
    }

    @Test
    @DisplayName("他の管理者が先に更新していたら、編集画面に戻してエラーメッセージを表示する（NF-32）")
    void updateConflict() throws Exception {
        given(equipmentService.update(anyLong(), anyInt(), anyString(), anyString(), anyLong(), any(), any(), anyLong()))
                .willThrow(new ConcurrentUpdateException());

        mockMvc.perform(updateRequest())
                .andExpect(redirectedUrl("/admin/equipment/50/edit"))
                .andExpect(flash().attribute("errorMessage", containsString("他の管理者がこのデータを先に更新しました")));
    }

    @Test
    @DisplayName("業務ルール違反（貸出中の状態変更など）は、項目の下に表示し、変更履歴も表示したまま（BR-22）")
    void updateBusinessRuleError() throws Exception {
        given(equipmentService.update(anyLong(), anyInt(), anyString(), anyString(), anyLong(), any(), any(), anyLong()))
                .willThrow(new BusinessRuleException("status", "貸出中のため「修理中」「廃棄」にはできません"));
        given(equipmentService.getEditView(50L)).willReturn(editView(true, 0));

        mockMvc.perform(updateRequest())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("貸出中のため「修理中」「廃棄」にはできません")))
                .andExpect(content().string(containsString("情シス 管理者1")))
                // 入力した値は残す（DB の値に戻さない）
                .andExpect(content().string(containsString("value=\"名前を変更\"")));
    }

    @Test
    @DisplayName("version が送られてこない更新は不正なリクエスト（400）")
    void updateWithoutVersion() throws Exception {
        mockMvc.perform(post("/admin/equipment/50").with(user(loginUser(Role.ADMIN))).with(csrf())
                        .param("assetNumber", "PC-0050")
                        .param("name", "名前")
                        .param("categoryId", "1")
                        .param("status", "AVAILABLE"))
                .andExpect(status().isBadRequest());

        verify(equipmentService, never()).update(anyLong(), anyInt(), any(), any(), anyLong(), any(), any(), anyLong());
    }

    @Test
    @DisplayName("資産番号の重複は、資産番号の下にメッセージを表示する（BR-23）")
    void createDuplicate() throws Exception {
        given(equipmentService.register(anyString(), anyString(), anyLong(), any(), any(), anyLong()))
                .willThrow(new BusinessRuleException("assetNumber", "この資産番号はすでに登録されています"));

        mockMvc.perform(post("/admin/equipment").with(user(loginUser(Role.ADMIN))).with(csrf())
                        .param("assetNumber", "PC-0001")
                        .param("name", "ThinkPad")
                        .param("categoryId", "1")
                        .param("status", "AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("この資産番号はすでに登録されています")));
    }
}
