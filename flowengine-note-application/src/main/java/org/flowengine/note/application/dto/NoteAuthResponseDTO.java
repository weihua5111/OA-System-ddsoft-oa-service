package org.flowengine.note.application.dto;

import java.time.LocalDateTime;

/**
 * DTO for auth response
 */
public record NoteAuthResponseDTO(
    Long id,
    Long noteId,
    Long accUserId,
    String accType,
    Long authUserId,
    String authType,
    LocalDateTime createTime
) {}
