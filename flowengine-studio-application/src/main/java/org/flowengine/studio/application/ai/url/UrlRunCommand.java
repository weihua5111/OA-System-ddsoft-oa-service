package org.flowengine.studio.application.ai.url;

import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;

/**
 * 20261227-chenweihua STUDIO-AI-22：URL 复刻 run 命令（受控抓取 → DOM SIR → Catalog → UI Document → 视觉 diff）。
 *
 * @param tenantId        租户ID（隔离与开关判定）
 * @param userId          发起用户ID
 * @param admin           是否管理员
 * @param projectId       归属项目ID（可空；不落库页面，仅作运行上下文）
 * @param pageId          目标页面ID（可空；URL 复刻不直接改页面）
 * @param url             目标页面 URL（http/https；由安全策略校验）
 * @param instruction     用户补充指令（可空）
 * @param generatePreview 是否渲染草稿预览并做视觉 diff 迭代
 * @param multiViewport   是否额外做 768/390 多视口渲染检查
 * @param expected        AI-24 评测期望标注（可空；仅评测时传入）
 * @param sessionId       复用 WorkAi 会话ID（可空）
 * @param workaiRunId     关联 WorkAi run（可空）
 */
public record UrlRunCommand(
        String tenantId,
        Long userId,
        boolean admin,
        Long projectId,
        Long pageId,
        String url,
        String instruction,
        boolean generatePreview,
        boolean multiViewport,
        VisionFidelityEvaluator.ExpectedSpec expected,
        String sessionId,
        String workaiRunId
) {
    public static UrlRunCommand of(String tenantId, Long userId, String url) {
        return new UrlRunCommand(tenantId, userId, false, null, null, url, null, true, true, null, null, null);
    }
}
