package org.flowengine.hr.domain.core.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 人事提醒规则（每类型一条）（表 hr_reminder_rule，V20261117_01）。
 * kind 未删除内唯一（部分索引 uk_hr_reminder_rule_kind）；enabled 是 PG boolean。
 *
 * <p>纯 POJO（M4 H1：表映射注解剥离至 infrastructure 侧 HrReminderRulePO，字段与 Jackson 契约键逐字不变）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
public class HrReminderRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 提醒类型（同 hr_reminder.kind，未删除内唯一） */
    private String kind;

    /** 提前天数 */
    private Integer aheadDays;

    /** 是否启用 */
    private Boolean enabled;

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
