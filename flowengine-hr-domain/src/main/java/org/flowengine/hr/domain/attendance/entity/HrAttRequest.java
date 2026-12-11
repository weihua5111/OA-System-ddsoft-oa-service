package org.flowengine.hr.domain.attendance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤单据（表 hr_att_request，V20261117_04）。
 * 请假/出差/外出/加班/补卡五类统一；契约 HrDocBase.status 映射 approval_status 列（照 B0 六单据口径）；
 * attachments 是 JSON 整块 text 列；补卡单 start_time=end_time=补卡时刻、hours=0；
 * overtime_rate 生效以 dayKind 实时推导为准；compensatory 仅休息日 2 倍可选（法定假 3 倍禁转调休）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_att_request")
public class HrAttRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 单据类型：leave 请假 / businessTrip 出差 / outing 外出 / overtime 加班 / punchFix 补卡 */
    private String kind;

    /** 申请人 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 假期类型 hr_leave_type.id（仅请假单据携带，其余为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long leaveTypeId;

    /** 开始时刻 yyyy-MM-dd HH:mm:ss（补卡单=补卡时刻） */
    private LocalDateTime startTime;

    /** 结束时刻（补卡单与 start_time 相同） */
    private LocalDateTime endTime;

    /** 时长小时数（补卡单 0；请假半天 4 / 加班 3 等） */
    private BigDecimal hours;

    /** 事由 */
    private String reason;

    /** 工作代理人 sys_user.user_id（可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long agentId;

    /** 加班倍率（工作日 1.5 / 休息日 2 / 法定假 3；非加班单 0，生效以 dayKind 实时推导为准） */
    private BigDecimal overtimeRate;

    /** 是否转调休（仅休息日 2 倍可选；法定假 3 倍禁转调休） */
    private Boolean compensatory;

    /** 附件 JSON 文本 [{name, url}]，整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 单据状态（契约 HrDocBase.status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected */
    // B4-T4：@JsonProperty("status") 对齐 attendance.ts HrAttRequest(HrDocBase).status 契约键（approvalStatus→status 出参别名）。
    @JsonProperty("status")
    private String approvalStatus;

    /** 审批流程实例 id（审批预留，对接 Flowable 前恒空） */
    private String processInstanceId;

    /** 审批人 */
    private String approvedBy;

    /** 审批时间 */
    private LocalDateTime approvedTime;

    /** 审批意见 */
    private String approvalComment;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;

    // ==================== 领域规则 ====================

    /** 五类单据白名单（与前端 attendance.ts HrAttRequestKind union 同口径） */
    private static final List<String> REQUEST_KINDS = List.of("leave", "businessTrip", "outing", "overtime", "punchFix");
    /** 需要班次解析的单据类型（加班按原始时长/补卡恒 0，不消费班次——requestHours 分支口径） */
    private static final List<String> SHIFT_KINDS = List.of("leave", "businessTrip", "outing");

    /** 单据类型必填（创建前置，先于白名单校验） */
    public static void requireKindSelected(String kind) {
        if (StringUtils.isBlank(kind)) {
            throw new ServiceException("请选择单据类型");
        }
    }

    /** 非白名单值拒绝落库（照 B0 validateContractStatus 口径） */
    public static void requireKind(String kind) {
        if (!REQUEST_KINDS.contains(kind)) {
            throw new ServiceException("单据类型非法，应为 leave/businessTrip/outing/overtime/punchFix");
        }
    }

    /** 申请人必填（归属锚点，不可迁移） */
    public static void requireUser(Long userId) {
        if (userId == null) {
            throw new ServiceException("请选择员工");
        }
    }

    /** 该类型单据是否消费班次（班次解析需仓储，解析本身留在应用层，此处只统一判定） */
    public static boolean needsShift(String kind) {
        return SHIFT_KINDS.contains(kind);
    }

    /** 附件空白归一 []（schema DEFAULT 口径） */
    public static String normalizeAttachments(String raw) {
        return StringUtils.isBlank(raw) ? "[]" : raw;
    }

    /** 取 datetime 的日期段（前端 doc.startTime.slice(0, 10) 口径）；不足 10 字符返回 null */
    public static String dateOf(String datetime) {
        return datetime != null && datetime.length() >= 10 ? datetime.substring(0, 10) : null;
    }

    /**
     * 可编辑状态门（前端 request/use-request-drawer.ts L29 editable 同口径）：仅草稿/已驳回。
     * pending/approved/effected/cancelled 冻结防改坏已生效余额联动；
     * 拒绝文案由调用方给出（修改/删除是不同入口对用户的不同说明），实体只统一判定。
     */
    public boolean isEditable() {
        return "draft".equals(approvalStatus) || "rejected".equals(approvalStatus);
    }

    /**
     * 创建缺省：leaveTypeId 仅请假携带、加班倍率创建态恒 0（生效以 dayKind 实时推导为准）、
     * compensatory false、状态 draft、未删除、乐观锁基数 0、审计四列（操作人/时间由应用层注入）。
     */
    public void initForCreate(String operator, LocalDateTime now) {
        this.leaveTypeId = "leave".equals(this.kind) ? this.leaveTypeId : null;
        this.overtimeRate = BigDecimal.ZERO;
        this.compensatory = this.compensatory != null && this.compensatory;
        this.approvalStatus = "draft";
        this.delFlag = "0";
        this.revision = 0;
        this.createBy = operator;
        this.createTime = now;
        this.updateBy = operator;
        this.updateTime = now;
    }

    /**
     * 应用编辑入参（先读后改补丁语义）：类型/时间/时长/事由/附件由应用层合并现值后整块覆盖
     * （leaveTypeId 仅请假携带）；agentId/compensatory/remark null 不动；
     * 不碰 userId/审批字段/overtimeRate；revision null 回退先读值。
     */
    public void applyUpdateFrom(HrAttRequest patch) {
        this.kind = patch.getKind();
        this.leaveTypeId = "leave".equals(patch.getKind()) ? patch.getLeaveTypeId() : null;
        this.startTime = patch.getStartTime();
        this.endTime = patch.getEndTime();
        this.hours = patch.getHours();
        this.reason = patch.getReason();
        this.attachments = patch.getAttachments();
        if (patch.getAgentId() != null) {
            this.agentId = patch.getAgentId();
        }
        if (patch.getCompensatory() != null) {
            this.compensatory = patch.getCompensatory();
        }
        if (patch.getRemark() != null) {
            this.remark = patch.getRemark();
        }
        fallbackRevision(patch.getRevision());
    }

    /** 冻结 DTO 无 revision 字段：null 回退先读值，显式携带覆盖（乐观锁基数，冲突仍由仓储 WHERE revision 裁定） */
    public void fallbackRevision(Integer revision) {
        this.revision = revision != null ? revision : this.revision;
    }

    /** 编辑审计：操作人/时间由应用层注入 */
    public void markUpdated(String operator, LocalDateTime now) {
        this.updateBy = operator;
        this.updateTime = now;
    }
}
