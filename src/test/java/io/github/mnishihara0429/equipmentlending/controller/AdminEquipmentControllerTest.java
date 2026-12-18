package io.github.mnishihara0429.equipmentlending.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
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
import io.github.mnishihara0429.equipmentlending.service.EquipmentService;
import jakarta.servlet.RequestDispatcher;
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
                .andExpect(content().string(not(containsString("value=\"DISPOSED\""))));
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
