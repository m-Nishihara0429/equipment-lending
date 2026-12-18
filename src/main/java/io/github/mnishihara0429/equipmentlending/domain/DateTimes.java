package io.github.mnishihara0429.equipmentlending.domain;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * 日時の扱いをまとめる。
 * DB（timestamptz）から読んだ日時は UTC で届くため、画面には日本時間に直して表示する。
 * サーバーの設定（タイムゾーン）に左右されないよう、日本時間を明示する。
 */
public final class DateTimes {

    /** 画面に表示するタイムゾーン（日本時間） */
    public static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");

    private DateTimes() {
    }

    /** 日本時間の日時に直す。null なら null */
    public static LocalDateTime toLocal(OffsetDateTime dateTime) {
        return dateTime == null ? null : dateTime.atZoneSameInstant(ZONE).toLocalDateTime();
    }
}
