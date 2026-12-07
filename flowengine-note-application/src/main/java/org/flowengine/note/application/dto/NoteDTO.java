package org.flowengine.note.application.dto;

import java.time.LocalDateTime;

/**
 * DTO for note response
 */
public record NoteDTO(
    Long id,
    Long userId,
    String noteContent,
    String noteDirectory,
    String noteLabel,
    String noteTitle,
    String noteLabelType,
    Long noteParentId,
    String noteSort,
    String noteShareUser,
    Long createBy,
    LocalDateTime createTime,
    Long updateBy,
    LocalDateTime updateTime,
    Integer isTop,
    Integer isStar
) {}
