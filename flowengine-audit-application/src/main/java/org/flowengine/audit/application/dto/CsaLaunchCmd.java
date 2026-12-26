package org.flowengine.audit.application.dto;

import java.util.List;

/**
 * CSA 批量派单入参：按 单位 × 流程 × 控制 生成任务。
 */
public record CsaLaunchCmd(
        List<CsaTaskCmd> targets
) {
}
