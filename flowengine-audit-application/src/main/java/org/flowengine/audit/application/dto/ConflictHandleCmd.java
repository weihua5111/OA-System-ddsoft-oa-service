package org.flowengine.audit.application.dto;

/** 冲突人工复核处理入参。 */
public record ConflictHandleCmd(String handleMeasure, String handler) {
}
