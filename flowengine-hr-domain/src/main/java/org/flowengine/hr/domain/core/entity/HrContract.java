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
 * 员工合同（表 hr_contract，V20261117_01）。
 * 20261117-chenweihua：attachments 是 JSON 整块 text 列；end_date 是到期提醒依据；parent_id 续签来源（首签为空）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_contract")
public class HrContract implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 合同类型（中文枚举，前端逐字）：劳动合同 / 劳务合同 / 实习协议 / 保密协议 / 竞业限制 / 培训服务期 */
    private String type;

    /** 签署日期 yyyy-MM-dd */
    private LocalDate signDate;

    /** 合同起始日期 yyyy-MM-dd */
    private LocalDate startDate;

    /** 合同到期日期 yyyy-MM-dd（到期提醒依据） */
    private LocalDate endDate;

    /** 签订次数（第 N 次签订） */
    private Integer signTimes;

    /** 续签来源合同 hr_contract.id（首签为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 合同状态：active 履行中 / expiring 临期 / expired 已到期 / terminated 已终止 / renewed 已续签 */
    private String contractStatus;

    /** 附件 JSON 文本 [{name, url}]，整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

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
