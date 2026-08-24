package org.flowengine.newscollect.application.dto;

/**
 * DTO for sort change request
 */
public record ChangeSortDTO(
    Long dragNodeId,
    Long targetNodeId,
    String mode
) {
    public static final String MODE_INNER = "inner";
    public static final String MODE_BEFORE = "before";
    public static final String MODE_AFTER = "after";
}
