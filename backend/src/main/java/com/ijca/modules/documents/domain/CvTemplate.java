package com.ijca.modules.documents.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Mẫu CV trong kho mẫu có phiên bản (T010, FR-CV-003, AUX-026, TC-038).
 * Hỗ trợ phân biệt rõ ngôn ngữ (vi / ja) và trạng thái PUBLISHED / DEPRECATED kèm bản thay thế.
 */
@Entity
@Table(name = "cv_template")
public class CvTemplate {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "code", nullable = false, updatable = false, length = 60)
    private String code;

    @Column(name = "name_vi", nullable = false, updatable = false, length = 150)
    private String nameVi;

    @Column(name = "name_ja", nullable = false, updatable = false, length = 150)
    private String nameJa;

    @Column(name = "description_vi", nullable = false, updatable = false, columnDefinition = "text")
    private String descriptionVi;

    @Column(name = "description_ja", nullable = false, updatable = false, columnDefinition = "text")
    private String descriptionJa;

    @Column(name = "supports_vi", nullable = false, updatable = false)
    private boolean supportsVi;

    @Column(name = "supports_ja", nullable = false, updatable = false)
    private boolean supportsJa;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, updatable = false, length = 20)
    private CvTemplateStatus status;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @Column(name = "replacement_template_id", updatable = false)
    private UUID replacementTemplateId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CvTemplate() {
        // Yêu cầu của JPA
    }

    public boolean supportsLanguage(String taskLang) {
        if ("vi".equals(taskLang)) {
            return supportsVi;
        }
        if ("ja".equals(taskLang)) {
            return supportsJa;
        }
        return false;
    }

    public List<String> supportedLanguages() {
        List<String> langs = new ArrayList<>(2);
        if (supportsVi) {
            langs.add("vi");
        }
        if (supportsJa) {
            langs.add("ja");
        }
        return List.copyOf(langs);
    }

    public boolean isDeprecated() {
        return status == CvTemplateStatus.DEPRECATED;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getNameVi() {
        return nameVi;
    }

    public String getNameJa() {
        return nameJa;
    }

    public String getDescriptionVi() {
        return descriptionVi;
    }

    public String getDescriptionJa() {
        return descriptionJa;
    }

    public boolean isSupportsVi() {
        return supportsVi;
    }

    public boolean isSupportsJa() {
        return supportsJa;
    }

    public CvTemplateStatus getStatus() {
        return status;
    }

    public int getVersion() {
        return version;
    }

    public UUID getReplacementTemplateId() {
        return replacementTemplateId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
