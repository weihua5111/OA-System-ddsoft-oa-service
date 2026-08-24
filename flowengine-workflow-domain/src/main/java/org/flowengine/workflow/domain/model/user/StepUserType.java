package org.flowengine.workflow.domain.model.user;

/**
 * 流程步骤用户类型枚举 —— 与前端 UserConfigPanel.vue 18 种用户类型严格对齐。
 *
 * <p>20260805-P0-fix (#19)：原枚举只覆盖 15 种英文 code（specificUser / userSelector ...），
 * 前端 UserConfigPanel.vue 实际发出了 18 种 (user/headOfDept/.../conditionUser)。
 * 旧实现 fromCode 无法识别这些值 → 走不到 UserResolveDomainService 对应分支 → 全部走 default 返回空。
 *
 * <p>前端 code 映射（来自 UserConfigPanel.vue 主办人 / 经办人 / 抄送人 三个 NSelect options）：
 * <pre>
 * 指定人                    user
 * 指定部门负责人              headOfDept
 * 指定部门副负责人            deputyHeadOfDept
 * 指定部门文员                deptClerk
 * 指定角色                    role
 * 指定职位                    position
 * 指定表单字段                stepformUser
 * 发起人                      flowStarter
 * 指定步骤主办人              stepSponsor
 * 指定步骤经办人              stepParticipant
 * 指定步骤抄送人              ccUser
 * 指定步骤主办人上级          sponsorSuperior
 * 指定步骤抄送人上级          ccSuperior
 * 发起人上级                  starterSuperior
 * 发起人部门负责人            starterDeptHead
 * 发起人部门副负责人          starterDeptDeputyHead
 * 发起人部门文员              starterDeptClerk
 * 条件用户                    conditionUser
 * </pre>
 *
 * <p>对老用户类型（specificUser / userSelector 等）保留兼容别名，避免历史数据 fully-失效。
 *
 * @author weihua
 * @since 2026-08-05
 */
public enum StepUserType {
    // ===== 主类型（与前端 UserConfigPanel.vue 18 选项对应）=====
    /** 指定人（直接选 userId） */
    USER("user", "指定人", ResolutionKind.USER_IDS),

    /** 指定部门负责人 */
    HEAD_OF_DEPT("headOfDept", "指定部门负责人", ResolutionKind.DEPT_LEADER),

    /** 指定部门副负责人 */
    DEPUTY_HEAD_OF_DEPT("deputyHeadOfDept", "指定部门副负责人", ResolutionKind.DEPT_DEPUTY),

    /** 指定部门文员 */
    DEPT_CLERK("deptClerk", "指定部门文员", ResolutionKind.DEPT_CLERK),

    /** 指定角色 */
    ROLE("role", "指定角色", ResolutionKind.ROLE_IDS),

    /** 指定职位 */
    POSITION("position", "指定职位", ResolutionKind.POSITION_IDS),

    /** 指定表单字段（userId / 用户名 / 部门ID 自动识别） */
    STEP_FORM_USER("stepformUser", "指定表单字段", ResolutionKind.STEP_FORM_USER),

    /** 发起人 */
    FLOW_STARTER("flowStarter", "发起人", ResolutionKind.FLOW_STARTER),

    /** 指定步骤主办人 */
    STEP_SPONSOR("stepSponsor", "指定步骤主办人", ResolutionKind.STEP_SPONSOR),

    /** 指定步骤经办人 */
    STEP_PARTICIPANT("stepParticipant", "指定步骤经办人", ResolutionKind.STEP_PARTICIPANT),

    /** 指定步骤抄送人 */
    CC_USER("ccUser", "指定步骤抄送人", ResolutionKind.CC_USER),

    /** 指定步骤主办人上级 */
    SPONSOR_SUPERIOR("sponsorSuperior", "指定步骤主办人上级", ResolutionKind.STEP_SPONSOR_SUPERIOR),

    /** 指定步骤抄送人上级 */
    CC_SUPERIOR("ccSuperior", "指定步骤抄送人上级", ResolutionKind.CC_USER_SUPERIOR),

    /** 发起人上级 */
    STARTER_SUPERIOR("starterSuperior", "发起人上级", ResolutionKind.STARTER_SUPERIOR),

    /** 发起人部门负责人 */
    STARTER_DEPT_HEAD("starterDeptHead", "发起人部门负责人", ResolutionKind.STARTER_DEPT_LEADER),

    /** 发起人部门副负责人 */
    STARTER_DEPT_DEPUTY("starterDeptDeputyHead", "发起人部门副负责人", ResolutionKind.STARTER_DEPT_DEPUTY),

    /** 发起人部门文员 */
    STARTER_DEPT_CLERK("starterDeptClerk", "发起人部门文员", ResolutionKind.STARTER_DEPT_CLERK),

    /** 条件用户 */
    CONDITION_USER("conditionUser", "条件用户", ResolutionKind.CONDITION_USER),

    // ===== 历史兼容别名（保留，避免历史数据失效）=====
    /** @deprecated 历史：等同于 USER */
    @Deprecated
    SPECIFIC_USER("specificUser", "指定用户(历史)", ResolutionKind.USER_IDS),

    /** @deprecated 历史：等同于 USER（旧的 userSelector 含义不同，仅做兼容） */
    @Deprecated
    USER_SELECTOR("userSelector", "用户选择(历史)", ResolutionKind.USER_IDS),

    /** @deprecated 历史：等同于 ROLE（前端不再用 deptSelector） */
    @Deprecated
    DEPT_SELECTOR("deptSelector", "部门选择(历史)", ResolutionKind.DEPT_IDS),

    /** @deprecated 历史：等同于 ROLE */
    @Deprecated
    ROLE_SELECTOR("roleSelector", "角色选择(历史)", ResolutionKind.ROLE_IDS),

    /** @deprecated 历史：等同于 POSITION */
    @Deprecated
    POSITION_SELECTOR("positionSelector", "职位选择(历史)", ResolutionKind.POSITION_IDS),

    /** @deprecated 历史：等同于 STARTER_SUPERIOR */
    @Deprecated
    LEADER_SELECTOR("leaderSelector", "上级选择(历史)", ResolutionKind.STARTER_SUPERIOR),

    /** @deprecated 历史：等同于 STEP_SPONSOR */
    @Deprecated
    STEP_USER("stepUser", "步骤用户(历史)", ResolutionKind.STEP_SPONSOR),

    /** @deprecated 历史：等同于 DEPT_IDS 但包含子部门 */
    @Deprecated
    ALL_DEPT_USER("allDeptUser", "部门所有用户(历史)", ResolutionKind.DEPT_IDS),

    /** @deprecated 历史：等同于 HEAD_OF_DEPT */
    @Deprecated
    DEPT_LEADER("deptLeader", "部门负责人(历史)", ResolutionKind.DEPT_LEADER),

    /** @deprecated 历史：等同于 DEPUTY_HEAD_OF_DEPT */
    @Deprecated
    DEPT_DEPUTY("deptDeputy", "部门副负责人(历史)", ResolutionKind.DEPT_DEPUTY),

    /** @deprecated 历史：等同于 STARTER_SUPERIOR */
    @Deprecated
    SUPERIOR("superior", "用户上级(历史)", ResolutionKind.STARTER_SUPERIOR),

    /** @deprecated 历史：等同于 HEAD_OF_DEPT 的父部门 */
    @Deprecated
    HEAD_OF_DEPT_TWO("headOfDeptTwo", "部门负责人第二层(历史)", ResolutionKind.DEPT_LEADER_PARENT);

    private final String code;
    private final String description;
    private final ResolutionKind kind;

    StepUserType(String code, String description, ResolutionKind kind) {
        this.code = code;
        this.description = description;
        this.kind = kind;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 解析策略分类（用于 UserResolveDomainService 路由）。
     */
    public ResolutionKind kind() {
        return kind;
    }

    /**
     * 根据代码获取枚举（找不到返回 null，不抛异常 —— 调用方按 null 视为"未知类型"）。
     */
    public static StepUserType fromCode(String code) {
        if (code == null || code.isEmpty()) {
            return null;
        }
        for (StepUserType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }

    /**
     * 解析策略分类：决定 {@link org.flowengine.workflow.domain.service.UserResolveDomainService}
     * 走哪一条分支（或调用哪个 Facade 方法）。
     */
    public enum ResolutionKind {
        /** 直接传 userId 列表（前端 type=user） */
        USER_IDS,
        /** 部门 ID 列表 → 部门下所有用户 */
        DEPT_IDS,
        /** 角色 ID 列表 → 角色下所有用户 */
        ROLE_IDS,
        /** 职位 ID 列表 → 职位下所有用户 */
        POSITION_IDS,
        /** 部门 ID → 部门负责人 */
        DEPT_LEADER,
        /** 部门 ID → 部门负责人（父部门） */
        DEPT_LEADER_PARENT,
        /** 部门 ID → 部门副负责人 */
        DEPT_DEPUTY,
        /** 部门 ID → 部门文员 */
        DEPT_CLERK,
        /** 流程发起人 */
        FLOW_STARTER,
        /** 启动人来访问查询其上级 */
        STARTER_SUPERIOR,
        /** 启动人部门负责人 */
        STARTER_DEPT_LEADER,
        /** 启动人部门副负责人 */
        STARTER_DEPT_DEPUTY,
        /** 启动人部门文员 */
        STARTER_DEPT_CLERK,
        /** 表单字段取值（userId / 用户名 / 部门ID 自动识别） */
        STEP_FORM_USER,
        /** 当前步骤主办人 */
        STEP_SPONSOR,
        /** 当前步骤经办人 */
        STEP_PARTICIPANT,
        /** 步骤主办人的上级 */
        STEP_SPONSOR_SUPERIOR,
        /** 步骤抄送人 */
        CC_USER,
        /** 步骤抄送人的上级 */
        CC_USER_SUPERIOR,
        /** 条件用户（由 ConditionUserAppService 解析） */
        CONDITION_USER
    }
}
