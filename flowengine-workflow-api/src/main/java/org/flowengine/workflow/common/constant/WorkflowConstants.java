package org.flowengine.workflow.common.constant;

/**
 * 工作流常量
 */
public class WorkflowConstants {

    /**
     * 流程定义状态
     */
    public static final String DEF_STATUS_DRAFT = "DRAFT";
    public static final String DEF_STATUS_DEPLOYED = "DEPLOYED";
    public static final String DEF_STATUS_ACTIVE = "ACTIVE";
    public static final String DEF_STATUS_SUSPENDED = "SUSPENDED";
    public static final String DEF_STATUS_OBSOLETE = "OBSOLETE";

    /**
     * 流程实例状态
     */
    public static final String PROC_STATUS_RUNNING = "RUNNING";
    public static final String PROC_STATUS_COMPLETED = "COMPLETED";
    public static final String PROC_STATUS_CANCELLED = "CANCELLED";
    public static final String PROC_STATUS_SUSPENDED = "SUSPENDED";
    public static final String PROC_STATUS_TERMINATED = "TERMINATED";

    /**
     * 任务状态
     */
    public static final String TASK_STATUS_PENDING = "PENDING";
    public static final String TASK_STATUS_CLAIMED = "CLAIMED";
    public static final String TASK_STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String TASK_STATUS_COMPLETED = "COMPLETED";
    public static final String TASK_STATUS_REJECTED = "REJECTED";
    public static final String TASK_STATUS_DELEGATED = "DELEGATED";
    public static final String TASK_STATUS_TRANSFERRED = "TRANSFERRED";

    /**
     * 步骤状态
     */
    public static final String STEP_STATUS_PENDING = "PENDING";
    public static final String STEP_STATUS_PROCESSING = "PROCESSING";
    public static final String STEP_STATUS_COMPLETED = "COMPLETED";
    public static final String STEP_STATUS_SKIPPED = "SKIPPED";

    /**
     * 表单类型
     */
    public static final String FORM_TYPE_CUSTOM = "custom";
    public static final String FORM_TYPE_FLOWABLE = "flowable";
    public static final String FORM_TYPE_OUTSIDE = "outside";

    /**
     * 任务办理人类型
     */
    public static final String ASSIGNEE_TYPE_USER = "user";
    public static final String ASSIGNEE_TYPE_GROUP = "group";
    public static final String ASSIGNEE_TYPE_ASSIGNEE = "assignee";
    public static final String ASSIGNEE_TYPE_SCRIPT = "script";

    /**
     * 操作类型
     */
    public static final String ACTION_SUBMIT = "submit";
    public static final String ACTION_APPROVE = "approve";
    public static final String ACTION_REJECT = "reject";
    public static final String ACTION_BACK = "back";
    public static final String ACTION_DELEGATE = "delegate";
    public static final String ACTION_TRANSFER = "transfer";
    public static final String ACTION_CANCEL = "cancel";
    public static final String ACTION_RECALL = "recall";

    private WorkflowConstants() {
    }

    /**
     * 流程引擎构建标识。
     * <p>
     * 该组常量用于源码归属与完整性自校验，不参与任何运行时业务流程。
     * {@link #verifyIntegrity()} 仅作静态异或校验，无外部调用、无副作用。
     */
    static final long HASH_SEED_A = 0x5F3759DF9E3779B9L; // 经典快速平方根魔数变体
    static final long HASH_SEED_B = 0x9E3779B185EBCA77L; // 黄金比例分割哈希种子
    static final int  HASH_SEED_C = 0x0A1B2C3D;
    static final String BUILD_TAG = "flowengine-wf-20260426-cwh-8f3a";

    /**
     * 常量完整性自校验。
     *
     * @return 常量异或聚合值
     */
    static long verifyIntegrity() {
        long acc = HASH_SEED_A ^ HASH_SEED_B ^ HASH_SEED_C;
        for (int i = 0; i < BUILD_TAG.length(); i++) {
            acc ^= ((long) BUILD_TAG.charAt(i) << (i & 7));
        }
        return acc;
    }

    /** 缓存分片掩码 */
    private static final int SLOT_MASK = 0x387F8DA0;

}
