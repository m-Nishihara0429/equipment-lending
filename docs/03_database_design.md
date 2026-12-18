# 備品貸出管理システム データベース設計書（ER図・テーブル定義）

| 項目 | 内容 |
|---|---|
| 版数 | 1.1 |
| 作成日 | 2026-12-18 |
| 状態 | 確定 |
| 元にする文書 | [01_requirements.md](01_requirements.md) v1.4、[02_screen_design.md](02_screen_design.md) v1.0 |
| データベース | PostgreSQL |

### 変更履歴

| 版数 | 日付 | 内容 |
|---|---|---|
| 0.1 | 2026-12-18 | 初版作成（たたき台） |
| 1.0 | 2026-12-18 | 確認事項 DB-1〜DB-5 を決定し確定 |
| 1.1 | 2026-12-18 | 実装（`V1__create_tables.sql`）に合わせ、users.email に小文字チェックの CHECK 制約を明記 |

---

## 1. 設計方針

| No | 方針 | 理由・対応する要件 |
|---|---|---|
| P-1 | テーブル名・列名は英小文字のスネークケース（例：`loan_requests`、`start_date`）。テーブル名は複数形 | PostgreSQL・Spring Boot で一般的な命名 |
| P-2 | 主キーは `id`（bigint、自動採番 `GENERATED ALWAYS AS IDENTITY`） | 業務上の値（資産番号・メールアドレス）は変更されうるため、主キーにしない |
| P-3 | ステータスなどの区分値は varchar で英大文字の値（例：`PENDING`）を保存し、CHECK 制約で許される値を限定する | Java の enum と対応させやすい。画面の日本語表記はプログラム側で変換する |
| P-4 | 日時は `timestamptz`（タイムゾーン付き）、日付だけの項目は `date` | R-A6。利用開始日・返却予定日は時刻を持たない |
| P-5 | 変更されるテーブルには `created_at`・`updated_at`・`version` を持たせる。`version` は楽観ロック用 | NF-32 |
| P-6 | 業務データは物理削除しない。外部キーは削除を拒否する設定（`ON DELETE RESTRICT`）にする | BR-19 |
| P-7 | 履歴系のテーブル（操作履歴・変更履歴・ログイン履歴）は追加のみ。アプリケーションから更新・削除する処理を作らない | BR-11、BR-18、NF-63 |
| P-8 | 「システム」による操作（自動取消・自動の状態変更）は、操作者の列を NULL にして表す | BR-11、BR-18、DB-2 |
| P-9 | データベースで守れるルールは制約で守り、アプリケーションでもチェックする（二重の防御） | NF-31、NF-32 |

## 2. ER図

```mermaid
erDiagram
    users ||--o{ loan_requests : "申請する"
    categories ||--o{ equipment : "分類する"
    equipment ||--o{ loan_requests : "申請される"
    loan_requests ||--|{ loan_request_histories : "操作が記録される"
    users |o--o{ loan_request_histories : "操作する"
    users |o--o{ change_histories : "変更する"
    users |o--o{ login_histories : "ログインする"

    users {
        bigint id PK
        varchar email UK "メールアドレス"
        varchar name "氏名"
        varchar password_hash "ハッシュ化したパスワード"
        varchar role "EMPLOYEE / ADMIN"
        boolean enabled "有効・無効"
        boolean password_change_required "パスワード変更が必要か"
        int failed_login_count "連続ログイン失敗回数"
        timestamptz locked_until "ロック解除日時"
    }
    categories {
        bigint id PK
        varchar name UK "カテゴリ名"
        int standard_loan_days "標準貸出日数"
    }
    equipment {
        bigint id PK
        varchar asset_number UK "資産番号"
        varchar name "名称"
        bigint category_id FK
        varchar status "AVAILABLE / IN_REPAIR / DISPOSED"
    }
    loan_requests {
        bigint id PK
        bigint equipment_id FK
        bigint applicant_id FK "申請者"
        date start_date "利用開始日"
        date due_date "返却予定日"
        varchar status "PENDING ほか"
    }
    loan_request_histories {
        bigint id PK
        bigint loan_request_id FK
        varchar action "APPLY ほか"
        bigint operator_id FK "NULL はシステム"
        timestamptz operated_at
    }
    change_histories {
        bigint id PK
        varchar target_type "USER / EQUIPMENT / CATEGORY"
        bigint target_id
        varchar field_name
        bigint operator_id FK "NULL はシステム"
    }
    login_histories {
        bigint id PK
        varchar email "入力されたメールアドレス"
        bigint user_id FK "該当ユーザーがいなければ NULL"
        varchar result "SUCCESS / FAILURE / LOCKED"
    }
```

※ ER図には主な列だけを書く。すべての列は 3章のテーブル定義を参照。

## 3. テーブル定義

凡例：**NN** = NOT NULL（必須）、**UK** = 一意（重複不可）、**FK** = 外部キー

### 3.1 users（ユーザー）

| 列名 | 型 | 制約 | 説明 | 対応 |
|---|---|---|---|---|
| id | bigint | PK | | |
| email | varchar(255) | NN、UK、CHECK（`email = lower(email)`） | ログインID。大文字・小文字を区別せず一意とする（小文字にそろえて保存） | F-01 |
| name | varchar(100) | NN | 氏名 | |
| password_hash | varchar(255) | NN | ハッシュ化したパスワード（BCrypt） | NF-01 |
| role | varchar(20) | NN、CHECK（`EMPLOYEE`、`ADMIN`） | 権限 | NF-03、F-28 |
| enabled | boolean | NN、初期値 true | 有効・無効。無効のユーザーはログインできない | BR-19、F-28 |
| password_change_required | boolean | NN、初期値 true | true の間は SC-02 以外を使えない | BR-21 |
| failed_login_count | integer | NN、初期値 0 | 連続ログイン失敗回数。成功で 0 に戻す | NF-07 |
| locked_until | timestamptz | | この日時まではログイン不可。NULL はロックなし | NF-07 |
| created_at | timestamptz | NN | 登録日時 | |
| updated_at | timestamptz | NN | 更新日時 | |
| version | integer | NN、初期値 0 | 楽観ロック用 | NF-32 |

※ 有効な管理者が2名以上（BR-17）は、複数行にまたがるルールのため制約では表せない。アプリケーションで更新前に件数を確認する。

### 3.2 categories（カテゴリ）

| 列名 | 型 | 制約 | 説明 | 対応 |
|---|---|---|---|---|
| id | bigint | PK | | |
| name | varchar(50) | NN、UK | カテゴリ名 | F-27 |
| standard_loan_days | integer | NN、CHECK（1〜90） | 標準貸出日数 | BR-05、BR-06、7.3 |
| created_at / updated_at / version | | | users と同じ | NF-32 |

### 3.3 equipment（備品）

| 列名 | 型 | 制約 | 説明 | 対応 |
|---|---|---|---|---|
| id | bigint | PK | | |
| asset_number | varchar(20) | NN、UK | 資産番号（例：PC-0001） | 6章 用語 |
| name | varchar(100) | NN | 名称（例：ThinkPad X1 Carbon） | |
| category_id | bigint | NN、FK → categories | カテゴリ | |
| status | varchar(20) | NN、CHECK（`AVAILABLE`、`IN_REPAIR`、`DISPOSED`） | 状態（利用可能／修理中／廃棄） | BR-09、BR-10 |
| note | varchar(500) | | 備考（型番・付属品など） | |
| created_at / updated_at / version | | | users と同じ | NF-32 |

※ テーブル名 `equipment` は英語で数えられない名詞のため、複数形にしない。
※ 「貸出中かどうか」は備品の状態に持たせず、申請テーブルから判定する（同じ情報を2か所に持つと食い違いが起きるため）。

### 3.4 loan_requests（利用申請）

| 列名 | 型 | 制約 | 説明 | 対応 |
|---|---|---|---|---|
| id | bigint | PK | 申請番号 | |
| equipment_id | bigint | NN、FK → equipment | 申請した備品（1申請1台） | BR-01 |
| applicant_id | bigint | NN、FK → users | 申請者 | BR-12、BR-13、NF-04 |
| start_date | date | NN | 利用開始日 | BR-02 |
| due_date | date | NN、CHECK（`due_date >= start_date`）、CHECK（`due_date - start_date + 1 <= 90`） | 返却予定日 | BR-03、BR-06 |
| purpose | varchar(500) | NN | 利用目的 | F-13 |
| over_standard_reason | varchar(500) | | 標準貸出日数を超える理由 | BR-05 |
| status | varchar(20) | NN、CHECK（下表の6値） | ステータス | 7.1 |
| reject_reason | varchar(500) | CHECK（却下なら必須） | 却下理由 | BR-07 |
| return_condition | varchar(20) | CHECK（`NORMAL`、`NEEDS_REPAIR`。返却済なら必須） | 返却時の備品の状態 | BR-10 |
| created_at / updated_at / version | | | users と同じ | NF-32 |

ステータスの値：

| 値 | 意味 |
|---|---|
| PENDING | 申請中 |
| APPROVED | 承認済 |
| REJECTED | 却下 |
| CANCELED | 取消（本人による取消・自動取消の両方。区別は操作履歴で行う） |
| LENT | 貸出中 |
| RETURNED | 返却済 |

**二重受付の防止（BR-04、NF-31、DB-1）**

```sql
-- 同じ備品で、有効な申請（申請中・承認済・貸出中）の期間が重なる行を登録できなくする
ALTER TABLE loan_requests ADD CONSTRAINT loan_requests_no_overlap
  EXCLUDE USING gist (
    equipment_id WITH =,
    daterange(start_date, due_date, '[]') WITH &&
  ) WHERE (status IN ('PENDING', 'APPROVED', 'LENT'));
```

- `daterange(start_date, due_date, '[]')` は「開始日〜終了日（両端を含む）」という期間を表す
- `&&` は「期間が重なる」という意味。同じ備品（`equipment_id WITH =`）で期間が重なる有効な申請が既にあると、登録がエラーになる
- 同時に2人が申請しても、データベースが片方だけを受け付けるので、アプリケーションのチェックをすり抜けても二重受付は起きない
- 利用には拡張機能 `btree_gist` が必要（`CREATE EXTENSION btree_gist;`）

**データベースでは守れないルール**（アプリケーションでチェックする）

| ルール | 理由 |
|---|---|
| BR-02 利用開始日は今日〜90日後 | 「今日」は毎日変わるため、制約にできない |
| BR-05 標準日数を超えるなら理由必須 | 標準日数はカテゴリ側の値で、後から変更されうるため |
| BR-09 修理中・廃棄の備品は申請不可 | 他のテーブル（equipment）の値に依存するため |
| BR-12・13 本人の申請は操作不可 | 操作した人は申請テーブルの列ではないため |
| 7.1 ステータスの遷移（NF-32） | 「変更前の値」と比べる必要があるため。`version` による楽観ロックと組み合わせる |

### 3.5 loan_request_histories（操作履歴）

| 列名 | 型 | 制約 | 説明 | 対応 |
|---|---|---|---|---|
| id | bigint | PK | | |
| loan_request_id | bigint | NN、FK → loan_requests | 対象の申請 | |
| action | varchar(20) | NN、CHECK（下表の7値） | 操作の種類 | BR-11 |
| from_status | varchar(20) | | 変更前のステータス（申請時は NULL） | BR-11 |
| to_status | varchar(20) | NN | 変更後のステータス | BR-11 |
| operator_id | bigint | FK → users | 操作したアカウント。NULL はシステム | BR-11、P-8 |
| operated_at | timestamptz | NN | 操作日時 | BR-11、NF-61 |

操作の値：`APPLY`（申請）、`APPROVE`（承認）、`REJECT`（却下）、`CANCEL`（取消）、`LEND`（貸出）、`RETURN`（返却）、`AUTO_CANCEL`（自動取消）

※ 却下理由・返却時の状態は loan_requests に持つ。この表は「誰が・いつ・何をしたか」に絞る。

### 3.6 change_histories（変更履歴）

| 列名 | 型 | 制約 | 説明 | 対応 |
|---|---|---|---|---|
| id | bigint | PK | | |
| target_type | varchar(20) | NN、CHECK（`USER`、`EQUIPMENT`、`CATEGORY`） | 変更したデータの種類 | BR-18 |
| target_id | bigint | NN | 変更したデータの id | BR-18 |
| action | varchar(20) | NN、CHECK（`CREATE`、`UPDATE`、`DELETE`、`PASSWORD_RESET`） | 操作の種類 | BR-18、BR-21 |
| field_name | varchar(50) | | 変更した項目（例：`role`）。登録・削除・パスワード初期化では NULL | BR-18 |
| old_value | varchar(500) | | 変更前の値 | BR-18 |
| new_value | varchar(500) | | 変更後の値 | BR-18 |
| operator_id | bigint | FK → users | 操作したアカウント。NULL はシステム | BR-18、P-8 |
| operated_at | timestamptz | NN | 操作日時 | BR-18 |

- 1回の更新で3項目を変えた場合は3行記録する（1項目1行。DB-3）
- `target_id` には外部キーを付けない。対象の種類によって参照先のテーブルが変わるため。また、削除したカテゴリの履歴も残すため
- **パスワード（ハッシュ値を含む）は記録しない。** パスワードの初期化は `PASSWORD_RESET` という操作があったことだけを記録する

### 3.7 login_histories（ログイン履歴）

| 列名 | 型 | 制約 | 説明 | 対応 |
|---|---|---|---|---|
| id | bigint | PK | | |
| email | varchar(255) | NN | ログイン画面で入力されたメールアドレス | NF-63 |
| user_id | bigint | FK → users | 該当するユーザー。存在しないメールアドレスなら NULL | NF-63 |
| result | varchar(20) | NN、CHECK（`SUCCESS`、`FAILURE`、`LOCKED`） | 結果（成功／失敗／ロック中のため拒否） | NF-07、NF-63 |
| ip_address | varchar(45) | NN | 接続元のIPアドレス（IPv6 でも入る長さ） | NF-63 |
| occurred_at | timestamptz | NN | 日時 | NF-63 |

## 4. インデックス

主キー・一意制約には自動でインデックスが作られる。それ以外に、よく使う検索のために次を作る。

| テーブル | 列 | 使う場面 |
|---|---|---|
| loan_requests | applicant_id | マイページ（SC-15） |
| loan_requests | status, due_date | 延滞一覧（SC-25）、返却リマインド・延滞通知（F-42） |
| loan_requests | status, start_date | 本日受け渡し予定（SC-21）、自動取消（F-41）、強調表示（BR-15） |
| loan_request_histories | loan_request_id | 申請詳細の操作履歴（SC-16、SC-23） |
| change_histories | target_type, target_id | 編集画面の変更履歴（SC-27、SC-30） |
| login_histories | occurred_at | ログイン履歴の期間検索（SC-31） |

※ 備品ごとの期間検索（SC-11、SC-12）は、二重受付防止の排他制約が作るインデックスを使える。

## 5. 決定事項

| No | 内容 | 決定内容（2026-12-18） | 検討した別案 |
|---|---|---|---|
| DB-1 | 同時申請による二重受付（NF-31）をどう防ぐか | PostgreSQL の **排他制約**（3.4 の SQL）で防ぐ。アプリケーションでも事前にチェックし、分かりやすいエラーメッセージを出す | 申請時に備品の行をロック（`SELECT ... FOR UPDATE`）して順番に処理する方法。ロックを取り忘れる処理があると防げないため不採用 |
| DB-2 | 「システム」による操作の操作者をどう表すか | 操作者の列を **NULL** にする | 「システム」というユーザーを users に1件作る方法。ログインできないユーザーが一覧や件数チェックに混ざるため不採用 |
| DB-3 | 変更履歴の持ち方 | **1項目1行**（3.6）。SQL で検索・表示しやすい | 1回の変更を1行にまとめ、変更内容を JSON 形式（jsonb 型）で持つ方法 |
| DB-4 | 備品に持たせる項目 | 資産番号・名称・カテゴリ・状態・備考の5つ | メーカー・型番・購入日・保管場所なども持たせる方法。資産会計はスコープ外のため不採用（型番は備考に書ける） |
| DB-5 | 利用日数の数え方（BR-05、BR-06） | **開始日と返却予定日の両方を含めて数える**（例：12/1〜12/3 は3日。当日返却は1日）。CHECK 制約は `due_date - start_date + 1 <= 90`。要件定義書 v1.4 の用語定義に反映 | 開始日を含めない数え方（12/1〜12/3 は2日） |
