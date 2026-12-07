package org.flowengine.note.application.dto;

/**
 * DTO for creating/deleting label.
 * 名称不在此处声明 @NotBlank：同一 DTO 也承载删除请求（仅带 id），
 * 删除时不该被创建态的校验拦下；非空校验放在 createLabel 入口。
 */
public record NoteLabelSaveDTO(
    Long id,
    String noteLabel,
    String noteLabelType
) {}
