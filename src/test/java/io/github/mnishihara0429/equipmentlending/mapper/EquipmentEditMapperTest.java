package io.github.mnishihara0429.equipmentlending.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.mnishihara0429.equipmentlending.domain.ChangeAction;
import io.github.mnishihara0429.equipmentlending.domain.ChangeHistory;
import io.github.mnishihara0429.equipmentlending.domain.ChangeTargetType;
import io.github.mnishihara0429.equipmentlending.domain.Equipment;
import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import io.github.mnishihara0429.equipmentlending.domain.LoanRequestStatus;
import io.github.mnishihara0429.equipmentlending.domain.Role;
import io.github.mnishihara0429.equipmentlending.domain.User;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * 備品の編集で使う SQL（更新・行ロック・申請の件数・変更履歴の取得）を、実際の PostgreSQL で確かめる。
 * 終わると ROLLBACK され、データは残らない。
 */
@SpringBootTest
@Transactional
class EquipmentEditMapperTest {

    @Autowired
    EquipmentMapper equipmentMapper;

    @Autowired
    CategoryMapper categoryMapper;

    @Autowired
    LoanRequestMapper loanRequestMapper;

    @Autowired
    ChangeHistoryMapper changeHistoryMapper;

    @Autowired
    UserMapper userMapper;

    /** 申請のデータはまだ登録する機能がないため、テストでは SQL で直接入れる */
    @Autowired
    JdbcTemplate jdbcTemplate;

    private long equipmentId;
    private long userId;

    @BeforeEach
    void insertData() {
        Equipment e = new Equipment();
        e.setAssetNumber("ZZTEST-EDIT");
        e.setName("編集テスト用");
        e.setCategoryId(categoryMapper.findAll().get(0).getId());
        e.setStatus(EquipmentStatus.AVAILABLE);
        equipmentMapper.insert(e);
        equipmentId = e.getId();

        User user = new User();
        user.setEmail("edit-test@example.com");
        user.setName("申請者テスト");
        user.setPasswordHash("hash");
        user.setRole(Role.EMPLOYEE);
        user.setEnabled(true);
        user.setPasswordChangeRequired(false);
        userMapper.insert(user);
        userId = user.getId();
    }

    private void insertRequest(LocalDate start, LoanRequestStatus status) {
        jdbcTemplate.update("""
                INSERT INTO loan_requests (equipment_id, applicant_id, start_date, due_date, purpose, status,
                                           reject_reason, return_condition)
                VALUES (?, ?, ?, ?, 'テスト', ?, ?, ?)
                """, equipmentId, userId, start, start.plusDays(2), status.name(),
                status == LoanRequestStatus.REJECTED ? "テスト" : null,
                status == LoanRequestStatus.RETURNED ? "NORMAL" : null);
    }

    @Test
    @DisplayName("version が一致すれば更新され version が1増える。古い version では0件で更新されない（NF-32）")
    void updateWithVersion() {
        Equipment current = equipmentMapper.findByIdForUpdate(equipmentId);
        assertThat(current.getVersion()).isZero();

        current.setName("更新後");
        current.setStatus(EquipmentStatus.IN_REPAIR);
        assertThat(equipmentMapper.update(current)).isEqualTo(1);

        Equipment after = equipmentMapper.findById(equipmentId);
        assertThat(after.getName()).isEqualTo("更新後");
        assertThat(after.getStatus()).isEqualTo(EquipmentStatus.IN_REPAIR);
        assertThat(after.getVersion()).isEqualTo(1);

        current.setName("古い画面からの更新"); // current の version は 0 のまま
        assertThat(equipmentMapper.update(current)).isZero();
        assertThat(equipmentMapper.findById(equipmentId).getName()).isEqualTo("更新後");
    }

    @Test
    @DisplayName("存在しない id は null")
    void findByIdNotFound() {
        assertThat(equipmentMapper.findById(-1)).isNull();
        assertThat(equipmentMapper.findByIdForUpdate(-1)).isNull();
    }

    @Test
    @DisplayName("申請の件数を、ステータスを指定して数えられる（BR-22）")
    void countRequests() {
        LocalDate base = LocalDate.of(2030, 1, 1);
        insertRequest(base, LoanRequestStatus.PENDING);
        insertRequest(base.plusDays(10), LoanRequestStatus.APPROVED);
        insertRequest(base.plusDays(20), LoanRequestStatus.LENT);
        insertRequest(base.plusDays(30), LoanRequestStatus.RETURNED);
        insertRequest(base.plusDays(40), LoanRequestStatus.REJECTED);

        assertThat(loanRequestMapper.countByEquipmentIdAndStatuses(equipmentId, LoanRequestStatus.beforeLending()))
                .isEqualTo(2);
        assertThat(loanRequestMapper.countByEquipmentIdAndStatuses(equipmentId, List.of(LoanRequestStatus.LENT)))
                .isEqualTo(1);
        assertThat(loanRequestMapper.countByEquipmentIdAndStatuses(-1, List.of(LoanRequestStatus.LENT)))
                .isZero();
    }

    @Test
    @DisplayName("変更履歴を操作者名付きで取得できる。システム操作（操作者なし）も取得できる（NF-62）")
    void findHistories() {
        changeHistoryMapper.insert(ChangeTargetType.EQUIPMENT, equipmentId, ChangeAction.CREATE,
                null, null, null, null);
        changeHistoryMapper.insert(ChangeTargetType.EQUIPMENT, equipmentId, ChangeAction.UPDATE,
                "name", "変更前", "変更後", userId);
        changeHistoryMapper.insert(ChangeTargetType.EQUIPMENT, equipmentId, ChangeAction.UPDATE,
                "status", "AVAILABLE", "IN_REPAIR", userId);
        // 他の備品・他の種類の履歴は含まれない
        changeHistoryMapper.insert(ChangeTargetType.USER, equipmentId, ChangeAction.UPDATE,
                "role", "EMPLOYEE", "ADMIN", userId);

        List<ChangeHistory> histories = changeHistoryMapper.findByTarget(ChangeTargetType.EQUIPMENT, equipmentId);

        // 同じトランザクション内は同じ日時になるため、記録した順に並ぶ
        assertThat(histories).extracting(ChangeHistory::getFieldName).containsExactly(null, "name", "status");
        assertThat(histories.get(0).getAction()).isEqualTo(ChangeAction.CREATE);
        assertThat(histories.get(0).getOperatorName()).isNull();
        assertThat(histories.get(1).getOperatorName()).isEqualTo("申請者テスト");
        assertThat(histories.get(1).getOldValue()).isEqualTo("変更前");
        assertThat(histories.get(1).getOperatedAt()).isNotNull();
    }
}
