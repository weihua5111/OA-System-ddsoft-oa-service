package org.flowengine.asset.application.dto;

public record AttachmentSaveDTO(String fileId, String fileName, String fileType, Long fileSize) {
}
