package org.flowengine.workflow.domain.model.opinion;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 审批意见领域模型（对应 fe_wf_opinion 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：OpinionApplicationService 由直连 OpinionMapper
 * 改为走 OpinionRepository 端口后，PO 不再出 infrastructure，按 OpinionPO
 * 字段集（含顺序）平移到领域模型。
 *
 * <p>opinion_type / approval_result 两列在库中是 integer，但业务层传字符串代码，
 * 故沿用 OpinionPO 的字符串↔整型转换语义（映射表与列真实值对齐）。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
public class Opinion {

    // ==================== opinion_type 字符串代码 ↔ integer 映射 ====================
    private static final Map<String, Integer> TYPE_CODE_TO_INT = new ConcurrentHashMap<>();
    private static final Map<Integer, String> TYPE_INT_TO_CODE = new ConcurrentHashMap<>();

    static {
        TYPE_CODE_TO_INT.put("normal",    1);
        TYPE_CODE_TO_INT.put("attachment", 2);
        TYPE_CODE_TO_INT.put("approve",   3);
        TYPE_CODE_TO_INT.put("reject",    4);
        TYPE_CODE_TO_INT.put("back",      5);
        TYPE_CODE_TO_INT.put("withdraw",  6);
        TYPE_CODE_TO_INT.put("forward",   7);
        TYPE_CODE_TO_INT.put("addSign",   8);
        TYPE_CODE_TO_INT.put("removeSign",9);
        TYPE_CODE_TO_INT.put("delegate",  10);
        TYPE_CODE_TO_INT.put("transfer",  11);
        TYPE_CODE_TO_INT.put("comment",   12);
        TYPE_CODE_TO_INT.put("addTempSign", 13);
        TYPE_CODE_TO_INT.put("unknown",   0);

        for (Entry<String, Integer> e : TYPE_CODE_TO_INT.entrySet()) {
            TYPE_INT_TO_CODE.put(e.getValue(), e.getKey());
        }
    }

    /**
     * 业务层调用：将字符串类型代码转换为数据库 integer 值。
     */
    public void setOpinionTypeStr(String typeCode) {
        this.opinionType = TYPE_CODE_TO_INT.getOrDefault(typeCode, 0);
    }

    /**
     * 业务层调用：获取当前 opinionType 对应的字符串代码。
     */
    public String getOpinionTypeStr() {
        return opinionType == null ? null : TYPE_INT_TO_CODE.getOrDefault(opinionType, "unknown");
    }

    // ==================== approval_result 字符串代码 ↔ integer 映射 ====================
    private static final Map<String, Integer> RESULT_CODE_TO_INT = new ConcurrentHashMap<>();
    private static final Map<Integer, String> RESULT_INT_TO_CODE = new ConcurrentHashMap<>();

    static {
        RESULT_CODE_TO_INT.put("pass",    1);
        RESULT_CODE_TO_INT.put("reject",  2);
        RESULT_CODE_TO_INT.put("back",    3);
        RESULT_CODE_TO_INT.put("withdraw",4);
        RESULT_CODE_TO_INT.put("unknown", 0);

        for (Entry<String, Integer> e : RESULT_CODE_TO_INT.entrySet()) {
            RESULT_INT_TO_CODE.put(e.getValue(), e.getKey());
        }
    }

    /**
     * 业务层调用：将字符串结果代码转换为数据库 integer 值。
     */
    public void setApprovalResultStr(String resultCode) {
        this.approvalResult = RESULT_CODE_TO_INT.getOrDefault(resultCode, 0);
    }

    /**
     * 业务层调用：获取当前 approvalResult 对应的字符串代码。
     */
    public String getApprovalResultStr() {
        return approvalResult == null ? null : RESULT_INT_TO_CODE.getOrDefault(approvalResult, "unknown");
    }

    // ==================== 字段定义 ====================

    /** 主键 */
    private Long id;

    /** 意见ID */
    private String opinionId;

    /** 实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 意见内容 */
    private String content;

    /** 意见类型（integer，数据库列 opinion_type） */
    private Integer opinionType;

    /** 用户ID（仅业务层使用，不落库） */
    private String userId;

    /** 登录名 */
    private String loginName;

    /** 用户名 */
    private String userName;

    /** 部门 */
    private String department;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 发布时间 */
    private LocalDateTime postTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 进度 */
    private String progress;

    /** 效率值 */
    private Integer efficiency;

    /** 强制提交状态 */
    private Integer forceStatus;

    /** 审批结果（integer，数据库列 approval_result） */
    private Integer approvalResult;

    /** 删除标志 */
    private Integer delFlag;

    /** 附件JSON */
    private String attachments;

    /** 评分 */
    private Integer score;

    /** 评分人ID */
    private String scoreUserId;

    /** 评分时间 */
    private LocalDateTime scoreTime;

    /** Flowable 任务ID */
    private String taskId;

    /** 步骤名称 */
    private String stepName;

    /** 审批人ID */
    private String approver;

    /** 审批人姓名 */
    private String approverName;

    /** 意见类型（另一含义，具体业务含义待确认） */
    private String type;

    /** 意见内容（与 content 含义相同，兼容旧字段名） */
    private String opinion;

    /** 审批结果（另一含义，与 approvalResult 含义重叠） */
    private String result;

    /** 审批时间 */
    private LocalDateTime approveTime;

    /** 节点类型 */
    private String nodeType;

    /** 任务类型 */
    private String taskType;

    /** 业务主键 */
    private String businessKey;

    /** 业务类型 */
    private String businessType;

    /** 租户ID */
    private Long tenantId;
}
