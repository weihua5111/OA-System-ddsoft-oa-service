package org.flowengine.note.application.dto;

/**
 * DTO for sharing note
 */
public record NoteShareDTO(
    Long noteId,
    String noteSharePeople,
    String noteShareAuth,
    String noteShareObjType,
    String noteAccAppUrl,
    String noteAccPcUrl
) {}
