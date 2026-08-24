package org.flowengine.note.application.dto;

import java.time.LocalDateTime;

/**
 * DTO for share response
 */
public record NoteShareResponseDTO(
    Long id,
    Long noteId,
    String noteSharePeople,
    String noteShareAuth,
    String noteShareObjType,
    String noteAccAppUrl,
    String noteAccPcUrl,
    String shareToken,
    LocalDateTime expireTime,
    Integer viewCount,
    LocalDateTime createTime
) {}
