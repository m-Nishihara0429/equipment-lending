package io.github.mnishihara0429.equipmentlending.service;

import io.github.mnishihara0429.equipmentlending.domain.ChangeAction;
import io.github.mnishihara0429.equipmentlending.domain.ChangeTargetType;
import io.github.mnishihara0429.equipmentlending.domain.Equipment;
import io.github.mnishihara0429.equipmentlending.domain.EquipmentStatus;
import io.github.mnishihara0429.equipmentlending.mapper.CategoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.ChangeHistoryMapper;
import io.github.mnishihara0429.equipmentlending.mapper.EquipmentMapper;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 備品管理（F-26）。
 */
@Service
public class EquipmentService {

    private final EquipmentMapper equipmentMapper;
    private final CategoryMapper categoryMapper;
    private final ChangeHistoryMapper changeHistoryMapper;

    public EquipmentService(EquipmentMapper equipmentMapper,
                            CategoryMapper categoryMapper,
                            ChangeHistoryMapper changeHistoryMapper) {
        this.equipmentMapper = equipmentMapper;
        this.categoryMapper = categoryMapper;
        this.changeHistoryMapper = changeHistoryMapper;
    }

    /**
     * 備品を検索する（管理者用。修理中・廃棄も含む）。
     *
     * @param keyword 資産番号・名称の部分一致。空なら絞り込まない
     */
    @Transactional(readOnly = true)
    public List<Equipment> search(String keyword, Long categoryId, EquipmentStatus status) {
        return equipmentMapper.search(toLikePattern(keyword), categoryId, status);
    }

    /**
     * 備品を登録し、変更履歴に記録する（BR-18）。
     *
     * @param operatorId 操作した管理者の id
     * @return 登録した備品の id
     */
    @Transactional
    public long register(String assetNumber, String name, long categoryId, EquipmentStatus status,
                         String note, long operatorId) {
        String normalizedAssetNumber = normalizeAssetNumber(assetNumber);
        // BR-24：画面の選択肢から外していても、送信データを書き換えられる可能性があるためサーバーでも確かめる
        if (status == null || !status.isRegistrable()) {
            throw new BusinessRuleException("status", "登録時の状態は「利用可能」か「修理中」を選んでください");
        }
        if (categoryMapper.findById(categoryId) == null) {
            throw new BusinessRuleException("categoryId", "カテゴリを選択してください");
        }
        // BR-23：資産番号の重複は不可。先に調べて分かりやすいメッセージを出す
        if (equipmentMapper.findByAssetNumber(normalizedAssetNumber) != null) {
            throw new BusinessRuleException("assetNumber", "この資産番号はすでに登録されています");
        }

        Equipment equipment = new Equipment();
        equipment.setAssetNumber(normalizedAssetNumber);
        equipment.setName(name.strip());
        equipment.setCategoryId(categoryId);
        equipment.setStatus(status);
        equipment.setNote(blankToNull(note));
        try {
            equipmentMapper.insert(equipment);
        } catch (DuplicateKeyException e) {
            // 調べた直後に他の管理者が同じ資産番号を登録した場合も、一意制約で防ぐ（二重の防御。P-9）
            throw new BusinessRuleException("assetNumber", "この資産番号はすでに登録されています");
        }

        changeHistoryMapper.insert(ChangeTargetType.EQUIPMENT, equipment.getId(), ChangeAction.CREATE,
                null, null, null, operatorId);
        return equipment.getId();
    }

    /** BR-23：前後の空白を除き、英字を大文字にそろえる（pc-0001 → PC-0001） */
    static String normalizeAssetNumber(String assetNumber) {
        return assetNumber.strip().toUpperCase(Locale.ROOT);
    }

    /**
     * 部分一致検索の LIKE パターンを作る。入力に含まれる % や _ は「任意の文字」ではなく
     * 文字そのものとして探すよう、\ を付けて無効化する（SQL の ESCAPE '\' と対応）。
     */
    static String toLikePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String escaped = keyword.strip()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
