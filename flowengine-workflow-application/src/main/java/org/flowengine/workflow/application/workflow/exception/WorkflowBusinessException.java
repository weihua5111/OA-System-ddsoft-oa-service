package org.flowengine.workflow.application.workflow.exception;

/**
 * v3.0 工作流业务异常 —— 携带 errorCode 用于 Controller 映射到 HTTP 状态码
 *
 * <p>约定 errorCode 与 HTTP 状态：
 * <ul>
 *   <li>ETAG_MISMATCH              → 412 Precondition Failed</li>
 *   <li>PROC_VERSION_NOT_FOUND     → 404 Not Found</li>
 *   <li>PROC_VERSION_NOT_DRAFT     → 409 Conflict（不能编辑已发布版本）</li>
 *   <li>PATCH_PATH_CONFLICT        → 409 Conflict（JSON Patch 路径冲突）</li>
 *   <li>STEP_LOCKED_BY_OTHER       → 409 Conflict（被别人持有锁）</li>
 *   <li>PROC_CONTENT_UNCHANGED     → 409 Conflict（哈希未变，不需发布）</li>
 *   <li>PROC_PUBLISH_SNAPSHOT_FAILED → 500 Internal Server Error</li>
 *   <li>STEP_SETTING_NOT_FOUND     → 404 Not Found（PR #1：步骤配置不存在）</li>
 *   <li>STEP_HAS_NO_APPROVER       → 400 Bad Request（PR #3：步骤未配置审批人）</li>
 *   <li>BPMN_STEP_NOT_FOUND        → 400 Bad Request（步骤 ID 不在 BPMN 节点中）</li>
 *   <li>PROC_VERSION_FROZEN        → 409 Conflict（版本已发布/归档，不可修改）</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
public class WorkflowBusinessException extends RuntimeException {

    private final String errorCode;
    private final Object data;

    public WorkflowBusinessException(String errorCode, String message) {
        this(errorCode, message, null);
    }

    public WorkflowBusinessException(String errorCode, String message, Object data) {
        super(message);
        this.errorCode = errorCode;
        this.data = data;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Object getData() {
        return data;
    }

    /** 412 etag 不匹配 */
    public static WorkflowBusinessException etagMismatch(String expected, String actual) {
        return new WorkflowBusinessException("ETAG_MISMATCH",
            "If-Match etag 已过期，请刷新后再试",
            new EtagInfo(expected, actual));
    }

    /** 404 找不到 (modelId, procVersion) */
    public static WorkflowBusinessException procVersionNotFound(Long modelId, Integer procVersion) {
        return new WorkflowBusinessException("PROC_VERSION_NOT_FOUND",
            "modelId=" + modelId + " proc_version=" + procVersion + " 不存在");
    }

    /** 409 不能编辑已发布/已归档版本 */
    public static WorkflowBusinessException procVersionNotDraft(Long modelId, Integer procVersion, String status) {
        return new WorkflowBusinessException("PROC_VERSION_NOT_DRAFT",
            "modelId=" + modelId + " proc_version=" + procVersion + " 状态为 " + status + "，不可编辑",
            new VersionStatusInfo(modelId, procVersion, status));
    }

    /** 409 JSON Patch 路径冲突 */
    public static WorkflowBusinessException patchPathConflict(String path) {
        return new WorkflowBusinessException("PATCH_PATH_CONFLICT",
            "JSON Patch 路径冲突或不存在：" + path,
            path);
    }

    /** 409 锁被别人持有 */
    public static WorkflowBusinessException lockedByOther(Long modelId, Integer procVersion,
                                                          String stepId, String ownerId) {
        return new WorkflowBusinessException("STEP_LOCKED_BY_OTHER",
            "step=" + stepId + " 正被 " + ownerId + " 编辑",
            new LockInfo(modelId, procVersion, stepId, ownerId));
    }

    /** 409 内容未变 */
    public static WorkflowBusinessException procContentUnchanged(String snapshotHash) {
        return new WorkflowBusinessException("PROC_CONTENT_UNCHANGED",
            "草稿与已发布版本完全一致，无需发布",
            snapshotHash);
    }

    /** 通用 500 */
    public static WorkflowBusinessException internal(String msg) {
        return new WorkflowBusinessException("INTERNAL_ERROR", msg);
    }

    /** 404 步骤配置不存在（PR #1） */
    public static WorkflowBusinessException stepSettingNotFound(String modelId, String stepId) {
        return new WorkflowBusinessException("STEP_SETTING_NOT_FOUND",
            "modelId=" + modelId + " stepId=" + stepId + " 不存在任何 step 配置");
    }

    /**
     * 404 步骤配置不存在，附带补充说明（2026-10-13）。
     *
     * <p>用于"确实是记录不存在、但需要说清为什么不存在"的场景。
     * 此前调用点把 payload 的主键 id 传进 {@link #stepSettingNotFound} 的第一个形参，
     * 而该形参语义是 modelId，报错文案便输出 {@code modelId=36}（实际是主键），
     * 与真实 modelId（19 位雪花 ID）完全对不上，极易把排查带偏。
     *
     * @param modelId 真实模型 ID
     * @param stepId  BPMN 节点 ID
     * @param reason  附加原因（主键失效 / 并发删除 等）
     */
    public static WorkflowBusinessException stepSettingNotFound(String modelId, String stepId, String reason) {
        return new WorkflowBusinessException("STEP_SETTING_NOT_FOUND",
            "modelId=" + modelId + " stepId=" + stepId + " 不存在任何 step 配置：" + reason);
    }

    /** 400 步骤未配置审批人（PR #3，硬阻塞） */
    public static WorkflowBusinessException stepHasNoApprover(String stepId) {
        return new WorkflowBusinessException("STEP_HAS_NO_APPROVER",
            "步骤未配置审批人：stepId=" + stepId + "。请在流程设计器配置主办人/经办人");
    }

    /** 400 BPMN 节点不存在（保存端点校验） */
    public static WorkflowBusinessException bpmnStepNotFound(String stepId) {
        return new WorkflowBusinessException("BPMN_STEP_NOT_FOUND",
            "BPMN 图中不存在节点：" + stepId);
    }

    /** 409 版本已冻结，不可编辑 */
    public static WorkflowBusinessException procVersionFrozen(String modelId, int procVersion) {
        return new WorkflowBusinessException("PROC_VERSION_FROZEN",
            "modelId=" + modelId + " procVersion=" + procVersion + " 已发布/归档，不可编辑");
    }

    // ===== 内嵌 DTO（异常 payload）=====

    public record EtagInfo(String expected, String actual) {}
    public record VersionStatusInfo(Long modelId, Integer procVersion, String status) {}
    public record LockInfo(Long modelId, Integer procVersion, String stepId, String ownerId) {}
}