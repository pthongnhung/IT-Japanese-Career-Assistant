package com.ijca.modules.opportunities.domain;

public enum JdJobState {
    QUEUED,
    RUNNING,
    VALIDATING,
    RETRY_WAIT,
    RECONCILING,
    SUCCEEDED,
    FAILED,
    CANCELLED
}
