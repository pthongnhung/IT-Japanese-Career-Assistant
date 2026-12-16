# T002 · Sơ đồ ERD (Entity-Relationship Diagram)

Tài liệu này mô tả sơ đồ quan hệ thực thể (ERD) của 6 bảng cốt lõi được tạo trong **T002** trên **PostgreSQL 16** (thuộc 2 module `identity` và `career` trong kiến trúc Modular Monolith).

---

## 1. Sơ đồ ERD tổng thể

```mermaid
erDiagram
    ACCOUNT {
        uuid id PK "ownerId / user_id"
        varchar_254 email_key UK "normalized lowercase"
        text password_hash "NOT NULL, non-blank"
        varchar_20 status "PENDING|ACTIVE|LOCKED|DELETED"
        timestamptz verified_at "nullable"
        timestamptz created_at
        timestamptz updated_at
    }

    PREFERENCE {
        uuid id PK
        uuid user_id FK, UK "1-1 với account"
        varchar_5 ui_lang "vi|ja"
        varchar_5 task_lang "vi|ja"
        varchar_5 feedback_lang "vi|ja"
        varchar_64 zone "IANA timezone"
        int rev "optimistic locking"
        timestamptz created_at
        timestamptz updated_at
    }

    CAREER_TARGET {
        uuid id PK
        uuid user_id FK "UQ(id, user_id)"
        varchar_50 role_code "UPPER, non-blank"
        varchar_20 level "INTERN..SENIOR"
        varchar_10 japanese_level "NONE|N5..N1"
        varchar_500 goal "5..500 chars"
        int rev "UQ(user_id, rev)"
        boolean is_active "Partial UQ WHERE TRUE"
        timestamptz created_at
    }

    PROFILE_VERSION {
        uuid id PK
        uuid user_id FK "UQ(id, user_id)"
        int rev "UQ(user_id, rev)"
        uuid target_id FK "Composite FK(target_id, user_id)"
        uuid parent_id FK "Composite FK(parent_id, user_id)"
        boolean is_current "Partial UQ WHERE TRUE"
        jsonb snapshot "immutable object snapshot"
        timestamptz created_at
    }

    PROFILE_PROJECT {
        uuid id PK
        uuid user_id FK "Composite FK với profile_version"
        uuid profile_version_id FK "UQ(profile_version_id, project_key)"
        varchar_120 project_key "normalized lowercase"
        varchar_200 name "non-blank"
        varchar_30 project_category "nullable: ACADEMIC|PERSONAL|TEAM"
        int team_size ">= 1"
        varchar_120 role_name "nullable"
        text contribution "non-blank"
        text result "nullable (không tự bịa số liệu)"
        varchar_500 evidence_url "nullable, https://"
        boolean confirmed "DEFAULT FALSE"
        timestamptz created_at
    }

    PROFILE_FACT {
        uuid id PK
        uuid user_id FK "Composite FK với profile_version"
        uuid profile_version_id FK "UQ(profile_version_id, field, fact_key)"
        varchar_80 field "UPPER, non-blank"
        varchar_120 fact_key "lowercase, non-blank"
        jsonb value "structured fact payload"
        varchar_30 source_type "SELF_DECLARED|IMPORTED_DOCUMENT|GITHUB|PROJECT"
        uuid source_id "nullable"
        varchar_255 locator "DEFAULT manual"
        boolean confirmed "DEFAULT FALSE"
        timestamptz created_at
    }

    ACCOUNT ||--o| PREFERENCE : "has_preferences (1-1)"
    ACCOUNT ||--o{ CAREER_TARGET : "owns_targets (1-N)"
    ACCOUNT ||--o{ PROFILE_VERSION : "owns_profile_versions (1-N)"
    CAREER_TARGET ||--o{ PROFILE_VERSION : "contextualizes (1-N, Composite FK)"
    PROFILE_VERSION ||--o{ PROFILE_VERSION : "parent_version (1-N, Composite FK)"
    PROFILE_VERSION ||--o{ PROFILE_PROJECT : "contains_projects (1-N, Composite FK)"
    PROFILE_VERSION ||--o{ PROFILE_FACT : "contains_facts (1-N, Composite FK)"
```

---

## 2. Tóm tắt các quan hệ bảo vệ chủ sở hữu (Composite Foreign Keys)

| Bảng con | Khóa ngoại ghép (Composite FK) | Bảng cha | Ý nghĩa bảo vệ dữ liệu |
|---|---|---|---|
| `profile_version` | `(target_id, user_id)` | `career_target (id, user_id)` | Tài khoản A không thể tham chiếu `career_target` thuộc tài khoản B. |
| `profile_version` | `(parent_id, user_id)` | `profile_version (id, user_id)` | Phiên bản hồ sơ của tài khoản A không thể trỏ `parent_id` sang phiên bản của tài khoản B. |
| `profile_project` | `(profile_version_id, user_id)` | `profile_version (id, user_id)` | Dự án mang `user_id = B` không thể gắn vào `profile_version` của `user_id = A`. |
| `profile_fact` | `(profile_version_id, user_id)` | `profile_version (id, user_id)` | Dữ kiện mang `user_id = B` không thể gắn vào `profile_version` của `user_id = A`. |

> Xem chi tiết cấu trúc cột, ràng buộc, index, Flyway migration, cơ chế nạp dữ liệu mẫu và các câu SQL kiểm thử tại [T002-database-design.md](T002-database-design.md).
