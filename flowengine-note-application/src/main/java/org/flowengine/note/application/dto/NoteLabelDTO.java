package org.flowengine.note.application.dto;

import java.time.LocalDateTime;

/**
 * DTO for label response
 */
public record NoteLabelDTO(
    Long id,
    Long userId,
    String noteLabel,
    String noteLabelType,
    LocalDateTime createTime
) {}
