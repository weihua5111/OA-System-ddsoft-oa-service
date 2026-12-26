package org.flowengine.audit.application.dto;

/**
 * 条目外部关联入参（制度 / 控制 / 合规义务 / 风险）。
 */
public record StdHandbookItemRelCmd(
        String relType,
        String relId,
        String relCode,
        String relName
) {
}
