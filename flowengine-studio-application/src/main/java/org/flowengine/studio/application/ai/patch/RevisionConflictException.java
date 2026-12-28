package org.flowengine.studio.application.ai.patch;

/**
 * 多轮编辑 baseRevision 冲突（创建补丁草稿时页面 revision 已变化）。
 * 仅用于草稿创建阶段的精确冲突归因（ServiceException 为 final，不强行继承）；
 * 编排器捕获后映射为稳定错误码 REVISION_CONFLICT，不创建/不修改草稿。
 * 20261227-chenweihua STUDIO-AI-10
 */
public class RevisionConflictException extends RuntimeException {

    public RevisionConflictException(String message) {
        super(message);
    }
}
