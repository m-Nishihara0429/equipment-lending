-- =====================================================================
-- V1: テーブル作成
-- 設計書: docs/03_database_design.md v1.0
-- Flyway がアプリ起動時に1回だけ実行する。実行済みのこのファイルは変更しないこと
-- （変更が必要になったら V2, V3 ... と新しいファイルを追加する）
-- =====================================================================

-- 排他制約（二重受付の防止）で「equipment_id が等しい」を扱うために必要（DB-1）
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ---------------------------------------------------------------------
-- 3.1 users（ユーザー）
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id                       bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email                    varchar(255) NOT NULL,
    name                     varchar(100) NOT NULL,
    password_hash            varchar(255) NOT NULL,
    role                     varchar(20)  NOT NULL,
    enabled                  boolean      NOT NULL DEFAULT true,
    password_change_required boolean      NOT NULL DEFAULT true,
    failed_login_count       integer      NOT NULL DEFAULT 0,
    locked_until             timestamptz,
    created_at               timestamptz  NOT NULL DEFAULT now(),
    updated_at               timestamptz  NOT NULL DEFAULT now(),
    version                  integer      NOT NULL DEFAULT 0,
    CONSTRAINT users_email_uk          UNIQUE (email),
    -- メールアドレスは小文字にそろえて保存し、大文字・小文字違いの重複登録を防ぐ
    CONSTRAINT users_email_lower_ck    CHECK (email = lower(email)),
    CONSTRAINT users_role_ck           CHECK (role IN ('EMPLOYEE', 'ADMIN')),
    CONSTRAINT users_failed_count_ck   CHECK (failed_login_count >= 0)
);

COMMENT ON TABLE  users IS 'ユーザー';
COMMENT ON COLUMN users.role IS '権限: EMPLOYEE=社員, ADMIN=管理者';
COMMENT ON COLUMN users.password_change_required IS 'true の間はパスワード変更画面以外を使えない (BR-21)';
COMMENT ON COLUMN users.locked_until IS 'この日時までログイン不可。NULL はロックなし (NF-07)';
COMMENT ON COLUMN users.version IS '楽観ロック用 (NF-32)';

-- ---------------------------------------------------------------------
-- 3.2 categories（カテゴリ）
-- ---------------------------------------------------------------------
CREATE TABLE categories (
    id                 bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name               varchar(50) NOT NULL,
    standard_loan_days integer     NOT NULL,
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),
    version            integer     NOT NULL DEFAULT 0,
    CONSTRAINT categories_name_uk      UNIQUE (name),
    CONSTRAINT categories_loan_days_ck CHECK (standard_loan_days BETWEEN 1 AND 90)
);

COMMENT ON TABLE  categories IS 'カテゴリ';
COMMENT ON COLUMN categories.standard_loan_days IS '標準貸出日数。これを超える申請は理由必須 (BR-05)';

-- ---------------------------------------------------------------------
-- 3.3 equipment（備品）
-- ---------------------------------------------------------------------
CREATE TABLE equipment (
    id           bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    asset_number varchar(20)  NOT NULL,
    name         varchar(100) NOT NULL,
    category_id  bigint       NOT NULL,
    status       varchar(20)  NOT NULL DEFAULT 'AVAILABLE',
    note         varchar(500),
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now(),
    version      integer      NOT NULL DEFAULT 0,
    CONSTRAINT equipment_asset_number_uk UNIQUE (asset_number),
    CONSTRAINT equipment_category_fk     FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT,
    CONSTRAINT equipment_status_ck       CHECK (status IN ('AVAILABLE', 'IN_REPAIR', 'DISPOSED'))
);

COMMENT ON TABLE  equipment IS '備品';
COMMENT ON COLUMN equipment.status IS '状態: AVAILABLE=利用可能, IN_REPAIR=修理中, DISPOSED=廃棄 (BR-09)';

-- ---------------------------------------------------------------------
-- 3.4 loan_requests（利用申請）
-- ---------------------------------------------------------------------
CREATE TABLE loan_requests (
    id                   bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    equipment_id         bigint       NOT NULL,
    applicant_id         bigint       NOT NULL,
    start_date           date         NOT NULL,
    due_date             date         NOT NULL,
    purpose              varchar(500) NOT NULL,
    over_standard_reason varchar(500),
    status               varchar(20)  NOT NULL DEFAULT 'PENDING',
    reject_reason        varchar(500),
    return_condition     varchar(20),
    created_at           timestamptz  NOT NULL DEFAULT now(),
    updated_at           timestamptz  NOT NULL DEFAULT now(),
    version              integer      NOT NULL DEFAULT 0,
    CONSTRAINT loan_requests_equipment_fk FOREIGN KEY (equipment_id) REFERENCES equipment (id) ON DELETE RESTRICT,
    CONSTRAINT loan_requests_applicant_fk FOREIGN KEY (applicant_id) REFERENCES users (id) ON DELETE RESTRICT,
    -- BR-03: 返却予定日は利用開始日以降
    CONSTRAINT loan_requests_period_ck    CHECK (due_date >= start_date),
    -- BR-06: 利用日数（両端を含む。DB-5）は90日以内
    CONSTRAINT loan_requests_max_days_ck  CHECK (due_date - start_date + 1 <= 90),
    CONSTRAINT loan_requests_status_ck    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELED', 'LENT', 'RETURNED')),
    -- BR-07: 却下なら却下理由が必須
    CONSTRAINT loan_requests_reject_reason_ck CHECK (status <> 'REJECTED' OR reject_reason IS NOT NULL),
    -- BR-10: 返却時の状態は「正常」「要修理」のどちらか（NULL は CHECK を通る）
    CONSTRAINT loan_requests_return_condition_ck CHECK (return_condition IN ('NORMAL', 'NEEDS_REPAIR')),
    -- BR-10: 返却済なら返却時の状態が必須
    CONSTRAINT loan_requests_returned_ck CHECK (status <> 'RETURNED' OR return_condition IS NOT NULL),
    -- BR-04 / NF-31: 同じ備品で、有効な申請（申請中・承認済・貸出中）の期間が重なる行を登録できない（DB-1）
    CONSTRAINT loan_requests_no_overlap EXCLUDE USING gist (
        equipment_id WITH =,
        daterange(start_date, due_date, '[]') WITH &&
    ) WHERE (status IN ('PENDING', 'APPROVED', 'LENT'))
);

COMMENT ON TABLE  loan_requests IS '利用申請';
COMMENT ON COLUMN loan_requests.status IS 'PENDING=申請中, APPROVED=承認済, REJECTED=却下, CANCELED=取消, LENT=貸出中, RETURNED=返却済';
COMMENT ON COLUMN loan_requests.over_standard_reason IS '標準貸出日数を超える理由 (BR-05)';
COMMENT ON COLUMN loan_requests.return_condition IS '返却時の状態: NORMAL=正常, NEEDS_REPAIR=要修理 (BR-10)';

-- ---------------------------------------------------------------------
-- 3.5 loan_request_histories（操作履歴）  ※追加のみ（BR-11）
-- ---------------------------------------------------------------------
CREATE TABLE loan_request_histories (
    id              bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    loan_request_id bigint      NOT NULL,
    action          varchar(20) NOT NULL,
    from_status     varchar(20),
    to_status       varchar(20) NOT NULL,
    operator_id     bigint,
    operated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT loan_request_histories_request_fk  FOREIGN KEY (loan_request_id) REFERENCES loan_requests (id) ON DELETE RESTRICT,
    CONSTRAINT loan_request_histories_operator_fk FOREIGN KEY (operator_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT loan_request_histories_action_ck   CHECK (action IN ('APPLY', 'APPROVE', 'REJECT', 'CANCEL', 'LEND', 'RETURN', 'AUTO_CANCEL')),
    CONSTRAINT loan_request_histories_from_ck     CHECK (from_status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELED', 'LENT', 'RETURNED')),
    CONSTRAINT loan_request_histories_to_ck       CHECK (to_status   IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELED', 'LENT', 'RETURNED'))
);

COMMENT ON TABLE  loan_request_histories IS '申請の操作履歴。追加のみで変更・削除しない (BR-11)';
COMMENT ON COLUMN loan_request_histories.operator_id IS '操作したユーザー。NULL はシステム（自動取消）(DB-2)';

-- ---------------------------------------------------------------------
-- 3.6 change_histories（変更履歴）  ※追加のみ（BR-18）
-- ---------------------------------------------------------------------
CREATE TABLE change_histories (
    id          bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    target_type varchar(20)  NOT NULL,
    -- 対象の種類で参照先が変わる・削除したカテゴリの履歴も残すため、外部キーは付けない
    target_id   bigint       NOT NULL,
    action      varchar(20)  NOT NULL,
    field_name  varchar(50),
    old_value   varchar(500),
    new_value   varchar(500),
    operator_id bigint,
    operated_at timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT change_histories_operator_fk FOREIGN KEY (operator_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT change_histories_target_ck   CHECK (target_type IN ('USER', 'EQUIPMENT', 'CATEGORY')),
    CONSTRAINT change_histories_action_ck   CHECK (action IN ('CREATE', 'UPDATE', 'DELETE', 'PASSWORD_RESET'))
);

COMMENT ON TABLE  change_histories IS 'ユーザー・備品・カテゴリの変更履歴。1項目1行、追加のみ (BR-18, DB-3)。パスワードは記録しない';
COMMENT ON COLUMN change_histories.operator_id IS '操作したユーザー。NULL はシステム (DB-2)';

-- ---------------------------------------------------------------------
-- 3.7 login_histories（ログイン履歴）  ※追加のみ（NF-63）
-- ---------------------------------------------------------------------
CREATE TABLE login_histories (
    id          bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email       varchar(255) NOT NULL,
    user_id     bigint,
    result      varchar(20)  NOT NULL,
    ip_address  varchar(45)  NOT NULL,
    occurred_at timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT login_histories_user_fk   FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT login_histories_result_ck CHECK (result IN ('SUCCESS', 'FAILURE', 'LOCKED'))
);

COMMENT ON TABLE  login_histories IS 'ログイン履歴。追加のみ (NF-63)';
COMMENT ON COLUMN login_histories.email IS 'ログイン画面で入力されたメールアドレス';
COMMENT ON COLUMN login_histories.user_id IS '該当するユーザー。存在しないメールアドレスなら NULL';

-- ---------------------------------------------------------------------
-- 4. インデックス（主キー・一意制約・排他制約のものは自動で作られる）
-- ---------------------------------------------------------------------
CREATE INDEX loan_requests_applicant_idx          ON loan_requests (applicant_id);
CREATE INDEX loan_requests_status_due_idx         ON loan_requests (status, due_date);
CREATE INDEX loan_requests_status_start_idx       ON loan_requests (status, start_date);
CREATE INDEX loan_request_histories_request_idx   ON loan_request_histories (loan_request_id);
CREATE INDEX change_histories_target_idx          ON change_histories (target_type, target_id);
CREATE INDEX login_histories_occurred_at_idx      ON login_histories (occurred_at);
