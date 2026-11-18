package org.flowengine.hr.domain.core.entity;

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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 异动单（调部门/调岗/调级/调薪/兼岗）（表 hr_transfer，V20261117_01）。
 * 20261117-chenweihua：types/beforeData/afterData 是 JSON 整块 text 列（契约 before/after 字段，避开保留字）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_transfer")
public class HrTransfer implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 异动类型数组 JSON 文本：dept / post / level / salary / otherPost */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String types;

    /** 异动前快照 JSON 文本 {deptId, postId, levelId, salary}（契约 before 字段） */
    // 20261117-chenweihua B4-T4：@JsonProperty("before")/("after") 对齐 core.ts HrTransfer.before/after 契约键（保留字改名出参别名）。
    @JsonProperty("before")
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String beforeData;

    /** 异动后快照 JSON 文本 {deptId, postId, levelId, salary}（契约 after 字段） */
    @JsonProperty("after")
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String afterData;

    /** 生效日期 yyyy-MM-dd */
    private LocalDate effectDate;

    /** 异动原因 */
    private String reason;

    /** 单据状态（契约 status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected */
    // 20261117-chenweihua B4-T4：@JsonProperty("status") 对齐 core.ts HrDocBase.status 契约键（approvalStatus→status 出参别名）。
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
