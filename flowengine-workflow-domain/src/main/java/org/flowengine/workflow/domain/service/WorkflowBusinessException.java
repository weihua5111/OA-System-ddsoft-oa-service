package org.flowengine.workflow.domain.service;

/**
 * 工作流业务异常。
 *
 * <p><b>本类承载两种既有契约，靠 {@link #getCode()} 是否为 null 区分</b>：
 * <ul>
 *   <li>{@code code != null}：<b>领域校验失败</b>。由 {@code (String message)} /
 *       {@code (int code, String message)} / {@code (WorkflowErrorCode)} 等构造器产生，
 *       {@code code} 是对外数字码（默认 400，或 {@link WorkflowErrorCode} 的码值）。
 *       处理方：{@code WorkflowDomainExceptionHandler} → {@code R.fail(code, msg)}。</li>
 *   <li>{@code code == null}：<b>接口契约失败</b>。由 {@code (String errorCode, String message)}
 *       与下方各静态工厂产生，{@code errorCode} 是语义码（如 {@code ETAG_MISMATCH}），
 *       {@code data} 是可选载荷。处理方：{@code WorkflowApplicationExceptionHandler}
 *       → {@code R.fail(msg)}（FAIL_CODE=500）；
 *       另由 {@code WorkflowExceptionHandler} 按 errorCode 映射 HTTP 状态。</li>
 * </ul>
 *
 * <p>这两套响应口径是<b>现网既有行为</b>，不是设计选择：领域校验失败回 400、
 * 接口契约失败回 500，前端按 code 分支已经这么写了。合并成一个类型是为了消除
 * 「同名两份定义」的认知负担，<b>不等于统一两者的响应</b>。
 * 因此 {@code catch (WorkflowBusinessException)} 的站点必须用
 * {@link #isContractFailure()} 收窄回原来那一侧，否则会静默改变错误响应与回滚语义。
 *
 * <p>errorCode 与 HTTP 状态映射（仅契约失败侧）：
 * <ul>
 *   <li>ETAG_MISMATCH              → 412 Precondition Failed</li>
 *   <li>PROC_VERSION_NOT_FOUND     → 404 Not Found</li>
 *   <li>PROC_VERSION_NOT_DRAFT     → 409 Conflict（不能编辑已发布版本）</li>
 *   <li>PATCH_PATH_CONFLICT        → 409 Conflict（JSON Patch 路径冲突）</li>
 *   <li>STEP_LOCKED_BY_OTHER       → 409 Conflict（被别人持有锁）</li>
 *   <li>PROC_CONTENT_UNCHANGED     → 409 Conflict（哈希未变，不需发布）</li>
 *   <li>PROC_PUBLISH_SNAPSHOT_FAILED → 500 Internal Server Error</li>
 *   <li>STEP_SETTING_NOT_FOUND     → 404 Not Found（步骤配置不存在）</li>
 *   <li>STEP_HAS_NO_APPROVER       → 400 Bad Request（步骤未配置审批人）</li>
 *   <li>BPMN_STEP_NOT_FOUND        → 400 Bad Request（步骤 ID 不在 BPMN 节点中）</li>
 *   <li>PROC_VERSION_FROZEN        → 409 Conflict（版本已发布/归档，不可修改）</li>
 * </ul>
 */
public class WorkflowBusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 对外数字码；为 null 表示这是接口契约失败，走 R.fail(msg) 口径。 */
    private final Integer code;

    /** 领域侧为 {@link WorkflowErrorCode} 的码值；契约侧为语义码（如 ETAG_MISMATCH）。 */
    private final String errorCode;

    /** 契约失败的可选项数据；领域侧恒为 null。 */
    private final Object data;

    // ==================== 领域校验失败 ====================

    public WorkflowBusinessException(String message) {
        super(message);
        this.code = 400;
        this.errorCode = null;
        this.data = null;
    }

    public WorkflowBusinessException(int code, String message) {
        super(message);
        this.code = code;
        this.errorCode = null;
        this.data = null;
    }

    public WorkflowBusinessException(String message, Throwable cause) {
        super(message, cause);
        this.code = 400;
        this.errorCode = null;
        this.data = null;
    }

    public WorkflowBusinessException(WorkflowErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = Integer.parseInt(errorCode.getCode());
        this.errorCode = errorCode.getCode();
        this.data = null;
    }

    public WorkflowBusinessException(WorkflowErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.code = Integer.parseInt(errorCode.getCode());
        this.errorCode = errorCode.getCode();
        this.data = null;
    }

    // ==================== 接口契约失败 ====================

    public WorkflowBusinessException(String errorCode, String message) {
        this(errorCode, message, null);
    }

    WorkflowBusinessException(String errorCode, String message, Object data) {
        super(message);
        // code 留空是本类型的核心判别位：非空=领域码，空=契约错误。不要图省事填 500。
        this.code = null;
        this.errorCode = errorCode;
        this.data = data;
    }

    /** 是否为接口契约失败（原 application 层那一套）。catch 站点据此收窄。 */
    public boolean isContractFailure() {
        return code == null;
    }

    public Integer getCode() {
        return code;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Object getData() {
        return data;
    }

    // ==================== 契约失败工厂 ====================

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

    /** 404 步骤配置不存在 */
    public static WorkflowBusinessException stepSettingNotFound(String modelId, String stepId) {
        return new WorkflowBusinessException("STEP_SETTING_NOT_FOUND",
            "modelId=" + modelId + " stepId=" + stepId + " 不存在任何 step 配置");
    }

    /**
     * 404 步骤配置不存在，附带补充说明。
     *
     * <p>用于「确实是记录不存在、但需要说清为什么不存在」的场景。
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

    /** 400 步骤未配置审批人（硬阻塞） */
    public static WorkflowBusinessException stepHasNoApprover(String stepId) {
        return new WorkflowBusinessException("STEP_HAS_NO_APPROVER",
            "步骤未配置审批人：stepId=" + stepId + "。请在流程设计器配置主办人/经办人");
    }

    /**
     * 400 目标步骤办理人为空。
     *
     * <p>产品规则：经办人必须有；主办人可有可无，有主办人时自动成为经办人之一。
     * 步骤配置无预设、提交时也未选人、且无任何方式解析出办理人时拦截提交，
     * 避免流程已流转但目标步骤无人办理。</p>
     */
    public static WorkflowBusinessException stepHandlerEmpty(String stepId) {
        return new WorkflowBusinessException("STEP_HANDLER_EMPTY",
            "流程步骤办理人（主办人或经办人）不能空：stepId=" + stepId
                + "。请在提交时选择办理人，或在流程设计器中为该步骤预设主办人/经办人");
    }

    /** 400 找不到经办人且步骤配置「不允许提交」（handleType=4） */
    public static WorkflowBusinessException stepSubmitForbidden(String stepId) {
        return new WorkflowBusinessException("STEP_SUBMIT_FORBIDDEN",
            "步骤找不到经办人，且该步骤配置为不允许提交：stepId=" + stepId);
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

    /**
     * 404 流程实例不存在或已删除。
     *
     * <p>原先详情页在实例查不到时返回一份只有默认按钮的空壳 VO，
     * 前端渲染出一个「能看但什么都没有」的页面，用户无从判断是流程不存在还是自己没权限。
     * 改为直接报错。</p>
     */
    public static WorkflowBusinessException instanceNotFound(String instId) {
        return new WorkflowBusinessException("INSTANCE_NOT_FOUND",
            "流程实例不存在或已删除：instId=" + instId);
    }

    /**
     * 410 流程实例已被软删除，只有管理员恢复后才能继续访问。
     *
     * <p>与 INSTANCE_NOT_FOUND 分开：用户从历史消息链接进来必须知道是「已删除」而不是
     * 「系统故障/不存在」，且提示要明确给出恢复途径。</p>
     */
    public static WorkflowBusinessException instanceDeleted(String instId) {
        return new WorkflowBusinessException("INSTANCE_DELETED",
            "流程已删除，请联系管理员恢复：instId=" + instId);
    }

    /** 409 流程已挂起冻结，不允许办理或写入业务数据。 */
    public static WorkflowBusinessException instanceFrozen(String instId) {
        return new WorkflowBusinessException("INSTANCE_FROZEN",
            "流程已经冻结不允许办理：instId=" + instId);
    }

    /**
     * 500 实例版本解析不出可用的步骤配置。
     *
     * <p>产品明确要求「不能加载其他非此版本的配置，不存在版本不符宁可回退默认布局的说法」。
     * 原先这里是回退默认布局 / 跨版本取最新，两者都会让用户看到一套「看起来正常」
     * 实则与配置无关的数据。</p>
     *
     * @param reason 具体原因（版本解析失败 / 该版本查不到配置 / 目标步骤无配置）
     */
    public static WorkflowBusinessException instanceVersionConfigMissing(
            String instId, String modelId, Integer procVersion, String reason) {
        return new WorkflowBusinessException("INSTANCE_VERSION_CONFIG_MISSING",
            "流程实例 " + instId + " 在 modelId=" + modelId + " procVersion=" + procVersion
                + " 下取不到步骤配置：" + reason);
    }

    /** 500 生效步骤在该版本的配置里不存在（多半是把别的版本的步骤 ID 传了进来） */
    public static WorkflowBusinessException instanceStepConfigMissing(
            String instId, Integer procVersion, String stepId) {
        return new WorkflowBusinessException("INSTANCE_STEP_CONFIG_MISSING",
            "流程实例 " + instId + " 的 V" + procVersion + " 配置中没有步骤 " + stepId + " 的配置");
    }

    /**
     * 500 生效步骤的按钮配置不可用（当前仅用于 JSON 解析失败的配置损坏场景）。
     *
     * <p>与 {@link #instanceStepConfigMissing} 区分开。步骤配置行是存在的，
     * 缺的是 {@code button_config} 这一列——报错文案要说清是哪一项没配，
     * 否则用户按「没有步骤配置」去排查会走偏。</p>
     *
     * <p>「没配按钮」已改为按空列表渲染，本异常只剩配置损坏这一条路径，
     * 避免把正常空态误报成服务端故障。</p>
     */
    public static WorkflowBusinessException instanceStepButtonConfigMissing(
            String instId, Integer procVersion, String stepId) {
        return new WorkflowBusinessException("INSTANCE_STEP_BUTTON_CONFIG_MISSING",
            "流程实例 " + instId + " 的 V" + procVersion + " 步骤 " + stepId
                + " 未配置操作按钮（button_config 为空）");
    }

    /** 409 实例已结束，业务数据不可再写 */
    public static WorkflowBusinessException instanceAlreadyEnded(String instId, Integer status) {
        return new WorkflowBusinessException("INSTANCE_ALREADY_ENDED",
            "流程实例 " + instId + " 已结束（status=" + status + "），不允许再修改其业务数据。"
                + "如确需更正，请新建流程并在本流程中注明。");
    }

    /** 403 当前用户不是该流程实例的参与人 */
    public static WorkflowBusinessException instanceAccessDenied(String instId) {
        // 文案刻意不带流程标题、发起人等任何业务信息：越权访问时不应泄露被访问对象的内容
        return new WorkflowBusinessException("INSTANCE_ACCESS_DENIED",
            "无权访问该流程实例（instId=" + instId + "）。只有新建人、办理人、被抄送人及管理员可以查看。");
    }

    /**
     * 500 步骤的表单配置只填了一半（有 formId 没 formVersion，或反之）。
     *
     * <p>不报这个错，表单侧 {@code getContent} 收到 {@code version=-1}
     * 会取该表单的<b>最新</b>版本，于是「流程 V8 的步骤」渲染出「表单最新版本」的内容——
     * 加载的不是此版本绑定的东西，却看起来完全正常，极难发现。</p>
     */
    public static WorkflowBusinessException formConfigIncomplete(String stepId, String formId, String formVersion) {
        String detail = (formId != null && !formId.isEmpty())
                ? "已配置 formId=" + formId + "，但缺少 formVersion"
                : "已配置 formVersion=" + formVersion + "，但缺少 formId";
        return new WorkflowBusinessException("FORM_CONFIG_INCOMPLETE",
            "步骤 " + stepId + " 的表单配置不完整：" + detail
                + "。缺版本号会让页面加载该表单的最新版本，而不是本流程版本绑定的版本，请补齐后重新保存步骤配置。");
    }

    /**
     * 500 共享表单的虚拟 formId 解析不出原始表单 ID。
     *
     * <p>流程设计器把「共享某步骤表单」的条目改写成
     * {@code share_<源步骤ID>_<原表单ID>}，并在同一条目上冗余写了 {@code shareStepId}。
     * 缺 {@code shareStepId}、或前缀与它对不上，说明这条配置写坏了。</p>
     *
     * <p>这里刻意不退回「截最后一个下划线」的老做法：源步骤 ID 本身含下划线
     * （如 {@code Activity_1t4e43w}），原表单 ID 也可能含下划线，截错一次就会
     * 拿着一个不存在的 formId 去写物理业务表，且表面完全正常。</p>
     */
    public static WorkflowBusinessException sharedFormIdUnresolvable(String stepId, String formId, String shareStepId) {
        String reason = (shareStepId == null || shareStepId.isEmpty())
                ? "缺少 shareStepId，无法确定共享源步骤"
                : "shareStepId=" + shareStepId + " 与 formId 前缀对不上";
        return new WorkflowBusinessException("SHARED_FORM_ID_UNRESOLVABLE",
            "步骤 " + stepId + " 的共享表单 ID 无法解析：formId=" + formId + "，" + reason
                + "。共享表单必须由流程设计器生成，请重新在该步骤上配置一次共享表单后保存。");
    }

    /**
     * 500 已结束流程无法定位「最后一个已办步骤」。
     *
     * <p>产品要求严格按字面执行——不许任何静默回退。实例状态是已结束，
     * 但 {@code fe_wf_inst_step} 里一行 {@code finish} 都没有，说明运行时数据本身不完整，
     * 此时回退 {@code current_step_id} 是在猜，猜错就会把另一个步骤的表单和按钮当成「最后一步」展示。</p>
     */
    public static WorkflowBusinessException instanceEndedStepUndetermined(String instId) {
        return new WorkflowBusinessException("INSTANCE_ENDED_STEP_UNDETERMINED",
            "流程实例 " + instId + " 状态为已结束，但没有任何已办步骤记录，无法确定生效步骤");
    }

    // ===== 内嵌 DTO（异常 payload）=====

    public record EtagInfo(String expected, String actual) {}
    public record VersionStatusInfo(Long modelId, Integer procVersion, String status) {}
    public record LockInfo(Long modelId, Integer procVersion, String stepId, String ownerId) {}
}