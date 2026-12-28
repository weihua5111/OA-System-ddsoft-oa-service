package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * STUDIO-AI-11-WP2：修复轮修正提议端口（由上层编排器接入模型驱动或测试桩）。
 * <p>
 * 入参为结构化错误回喂（{@link RepairFeedback}）；返回修正后的完整候选文档（与输入同形），
 * 返回 null 表示本轮无法给出修正，编排器会按失败分类结束且不会静默丢错误。
 * 20261227-chenweihua
 */
@FunctionalInterface
public interface RepairProposalPort {

    JsonNode propose(RepairFeedback feedback);
}
