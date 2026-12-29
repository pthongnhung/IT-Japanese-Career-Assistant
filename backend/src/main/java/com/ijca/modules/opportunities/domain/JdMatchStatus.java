package com.ijca.modules.opportunities.domain;

/**
 * Trạng thái đối chiếu từng dòng yêu cầu JD theo bằng chứng (T009, FR-JD-002, BR-007, BR-014).
 * Tách biệt rõ dữ kiện chờ xác minh (NEEDS_VERIFICATION) khỏi mục thiếu bằng chứng (MISSING_EVIDENCE).
 */
public enum JdMatchStatus {
    MET,
    PARTIAL,
    NEEDS_VERIFICATION,
    MISSING_EVIDENCE,
    UNCLEAR
}
