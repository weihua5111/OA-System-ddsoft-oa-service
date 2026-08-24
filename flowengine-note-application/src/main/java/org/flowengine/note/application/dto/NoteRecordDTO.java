package org.flowengine.note.application.dto;

import java.time.LocalDateTime;

/**
 * DTO for record response
 */
public record NoteRecordDTO(
    Long id,
    Long noteId,
    String accDriver,
    String accIp,
    String recordType,
    String recordInfo,
    Long userId,
    LocalDateTime createTime
) {}
