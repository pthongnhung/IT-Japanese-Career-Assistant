package com.ijca.modules.opportunities.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.ijca.modules.opportunities.domain.LocalSimulatedJdExtractor.ExtractedRequirement;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Kiểm thử đơn vị cho bộ trích xuất mô phỏng cục bộ (L07):
 * - Nhận diện đồng bộ các dạng tiêu đề MUST, [MUST], MUST:, REQUIRED, REQUIRED QUALIFICATIONS và PREFERRED.
 * - Không nhận nhầm từ khóa nằm giữa câu thành tiêu đề mục.
 * - Giữ nguyên văn bản gốc và khớp chính xác tọa độ [startOffset, endOffset).
 */
class LocalSimulatedJdExtractorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "MUST",
            "[MUST]",
            "MUST:",
            "REQUIRED",
            "REQUIRED QUALIFICATIONS",
            "REQUIRED QUALIFICATIONS:"
    })
    void shouldRecognizeMustHeadingVariantsAndPreserveExactQuoteOffsets(String heading) {
        String jd = heading + "\n"
                + "Java backend development.\n"
                + "PREFERRED\n"
                + "Docker container workflow.\n";

        List<ExtractedRequirement> extracted = LocalSimulatedJdExtractor.extract(jd, "vi");

        ExtractedRequirement javaReq = extracted.stream()
                .filter(r -> "JAVA".equals(r.skillCode()))
                .findFirst()
                .orElseThrow();
        ExtractedRequirement dockerReq = extracted.stream()
                .filter(r -> "DOCKER".equals(r.skillCode()))
                .findFirst()
                .orElseThrow();

        assertThat(javaReq.category()).isEqualTo(JdRequirementCategory.MUST);
        assertThat(jd.substring(javaReq.startOffset(), javaReq.endOffset())).isEqualTo("Java backend development");
        assertThat(javaReq.quote()).isEqualTo("Java backend development");

        assertThat(dockerReq.category()).isEqualTo(JdRequirementCategory.PREFERRED);
        assertThat(jd.substring(dockerReq.startOffset(), dockerReq.endOffset())).isEqualTo("Docker container workflow");
        assertThat(dockerReq.quote()).isEqualTo("Docker container workflow");
    }

    @Test
    void shouldNotMisclassifyMidSentenceKeywordsAsSectionHeadings() {
        String jd = "PREFERRED\n"
                + "Our engineering team says candidates must keep code clean.\n"
                + "Spring Boot experience.\n"
                + "Another sentence mentions preferred style for documentation.\n"
                + "PostgreSQL experience.\n";

        List<ExtractedRequirement> extracted = LocalSimulatedJdExtractor.extract(jd, "vi");

        // Dòng "Our engineering team says candidates must keep code clean." KHÔNG được biến thành tiêu đề MUST,
        // nên ngữ cảnh sectionContext vẫn là PREFERRED cho dòng "Spring Boot experience." ở dưới.
        ExtractedRequirement springReq = extracted.stream()
                .filter(r -> "SPRING_BOOT".equals(r.skillCode()))
                .findFirst()
                .orElseThrow();
        ExtractedRequirement pgReq = extracted.stream()
                .filter(r -> "POSTGRESQL".equals(r.skillCode()))
                .findFirst()
                .orElseThrow();

        assertThat(springReq.category()).isEqualTo(JdRequirementCategory.PREFERRED);
        assertThat(jd.substring(springReq.startOffset(), springReq.endOffset())).isEqualTo("Spring Boot experience");

        assertThat(pgReq.category()).isEqualTo(JdRequirementCategory.PREFERRED);
        assertThat(jd.substring(pgReq.startOffset(), pgReq.endOffset())).isEqualTo("PostgreSQL experience");
    }
}
