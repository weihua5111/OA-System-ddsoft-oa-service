package org.flowengine.studio.application.ai.vision.run;

import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;

/**
 * 20261227-chenweihua STUDIO-AI-21：图片复刻 run 命令（受管资产 → SIR → Catalog → UI Document → 视觉 diff）。
 *
 * @param tenantId        租户ID（隔离与开关判定）
 * @param userId          发起用户ID
 * @param admin           是否管理员
 * @param projectId       归属项目ID（可空；不落库页面，仅作运行上下文）
 * @param pageId          目标页面ID（可空；图片复刻不直接改页面）
 * @param assetId         受管视觉资产ID（必须先经上传安全校验登记）
 * @param instruction     用户补充指令（可空；不存原图 base64）
 * @param generatePreview 是否渲染草稿预览并做视觉 diff 迭代
 * @param multiViewport   是否额外做 768/390 多视口渲染检查（默认 true）
 * @param expected        AI-24 评测期望标注（可空；仅评测时传入）
 * @param sessionId       复用 WorkAi 会话ID（可空）
 * @param workaiRunId     关联 WorkAi run（可空）
 */
public record VisionRunCommand(
        String tenantId,
        Long userId,
        boolean admin,
        Long projectId,
        Long pageId,
        Long assetId,
        String instruction,
        boolean generatePreview,
        boolean multiViewport,
        VisionFidelityEvaluator.ExpectedSpec expected,
        String sessionId,
        String workaiRunId
) {
    public static VisionRunCommand of(String tenantId, Long userId, Long assetId, String instruction) {
        return new VisionRunCommand(tenantId, userId, false, null, null, assetId, instruction,
                true, true, null, null, null);
    }
}
