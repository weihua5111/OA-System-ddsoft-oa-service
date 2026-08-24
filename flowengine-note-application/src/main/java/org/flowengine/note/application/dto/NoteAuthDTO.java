package org.flowengine.note.application.dto;

/**
 * DTO for permission operation
 */
public record NoteAuthDTO(
    Long noteId,
    Long accUserId,
    String accType
) {}
