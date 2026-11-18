package org.flowengine.hr.domain.attendance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 考勤单据（表 hr_att_request，V20261117_04）。
 * 20261117-chenweihua：请假/出差/外出/加班/补卡五类统一；契约 HrDocBase.status 映射 approval_status 列（照 B0 六单据口径）；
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
    // 20261117-chenweihua B4-T4：@JsonProperty("status") 对齐 attendance.ts HrAttRequest(HrDocBase).status 契约键（approvalStatus→status 出参别名）。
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
}
