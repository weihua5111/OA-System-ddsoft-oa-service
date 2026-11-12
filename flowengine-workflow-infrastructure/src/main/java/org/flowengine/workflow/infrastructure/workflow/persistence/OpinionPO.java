package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 审批意见持久化对象 - 对应 fe_wf_opinion 表
 *
 * 注意：
 * 1. 数据库表中不存在 user_id 列（真实列名是 login_name），对应 PO 字段需标记 @TableField(exist=false)
 * 2. opinion_type 列在数据库中是 integer 类型，但全系统服务层都传字符串代码（approve/reject 等），
 *    用 opinionType(Integer) + opinionTypeStr(String) 分离存储层与业务层。
 *    存储层(INSERT SELECT): opinionTypeStr → integer 列
 *    业务层(setOpinionType): 接收字符串，自动转换为 integer
 * 3. 20260724-修复：approval_result 列也是 integer，全系统传字符串，需要同样处理。
 */
@Data
@TableName("fe_wf_opinion")
public class OpinionPO {

    // ==================== 意见类型常量（数据库 integer → 业务 String） ====================
    // 映射表由静态初始化块填充，所有 integer 值与 fe_wf_opinion 表 real 列值完全对齐
    private static final Map<String, Integer> TYPE_CODE_TO_INT = new ConcurrentHashMap<>();
    private static final Map<Integer, String> TYPE_INT_TO_CODE = new ConcurrentHashMap<>();

    static {
        // opinion_type integer → string code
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
        // 兜底：未知类型存 0
        TYPE_CODE_TO_INT.put("unknown",   0);

        // 反向映射
        for (Entry<String, Integer> e : TYPE_CODE_TO_INT.entrySet()) {
            TYPE_INT_TO_CODE.put(e.getValue(), e.getKey());
        }
    }

    /**
     * 业务层调用：将字符串类型代码转换为数据库 integer 值。
     * 例：setOpinionTypeStr("reject") → opinionType = 4
     */
    public void setOpinionTypeStr(String typeCode) {
        // ConcurrentHashMap 不允许 null key，getOrDefault(null, ..) 会 NPE；null 按未知代码落 0
        this.opinionType = typeCode == null ? 0 : TYPE_CODE_TO_INT.getOrDefault(typeCode, 0);
    }

    /**
     * 20260801-修复：fe_wf_opinion.opinion_id 是 NOT NULL，
     * 但驳回/转发/加签/减签/撤回等 10+ 处业务代码忘 setOpinionId。
     * 这里在 setter 里做兜底：调用方没传 opinionId 时自动生成 UUID。
     * 业务侧如有特殊命名需求，可继续 setOpinionId("xxx") 覆盖。
     */
    public void setOpinionId(String opinionId) {
        this.opinionId = (opinionId == null || opinionId.isEmpty())
                ? java.util.UUID.randomUUID().toString().replace("-", "")
                : opinionId;
    }

    /**
     * 业务层调用：获取当前 opinionType 对应的字符串代码。
     * 例：opinionType = 4 → "reject"
     */
    public String getOpinionTypeStr() {
        return opinionType == null ? null : TYPE_INT_TO_CODE.getOrDefault(opinionType, "unknown");
    }

    // ==================== approval_result 映射（同上） ====================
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

    public void setApprovalResultStr(String resultCode) {
        // 同 setOpinionTypeStr：ConcurrentHashMap 不允许 null key
        this.approvalResult = resultCode == null ? 0 : RESULT_CODE_TO_INT.getOrDefault(resultCode, 0);
    }

    public String getApprovalResultStr() {
        return approvalResult == null ? null : RESULT_INT_TO_CODE.getOrDefault(approvalResult, "unknown");
    }

    // ==================== 字段定义 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 意见ID */
    private String opinionId;

    /** 实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 意见内容 */
    private String content;

    /**
     * 意见类型（integer，数据库列 opinion_type）
     * 由 setOpinionTypeStr / getOpinionTypeStr 转换
     */
    private Integer opinionType;

    /**
     * 用户ID（仅业务层使用，不落库）
     * 数据库表中不存在 user_id 列（真实列名是 login_name）
     */
    @TableField(exist = false)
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

    /**
     * 审批结果（integer，数据库列 approval_result）
     * 由 setApprovalResultStr / getApprovalResultStr 转换
     */
    private Integer approvalResult;

    /** 删除标志 */
    private Integer delFlag;

    /**
     * 附件JSON
     * fe_wf_opinion 表中有 attachments 列（注释："附件JSON"）
     */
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

    /** 意见内容（opinion 与 content 字段含义相同，兼容旧字段名） */
    private String opinion;

    /** 审批结果（另一含义，result 与 approval_result 含义重叠） */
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
