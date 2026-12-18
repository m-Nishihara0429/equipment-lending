package io.github.mnishihara0429.equipmentlending.service;

/**
 * 備品の更新結果。
 *
 * @param changed             変更した項目があったか（なければ何も更新していない）
 * @param madeUnavailable     状態を「修理中」「廃棄」に変えたか
 * @param pendingRequestCount 申請中・承認済の申請の件数（BR-22 の案内に使う）
 */
public record EquipmentUpdateResult(boolean changed, boolean madeUnavailable, int pendingRequestCount) {

    /** BR-22：申請者への連絡を促す案内が必要か */
    public boolean needsContact() {
        return madeUnavailable && pendingRequestCount > 0;
    }
}
