package org.flowengine.hr.domain.core.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 人事提醒（生日/周年/转正/合同/证照/退休）（表 hr_reminder，V20261117_01）。
 * handled 是 PG boolean 直接映射 Boolean；契约 text 字段映射 content 列。
 *
 * <p>纯 POJO（M4 H2：表映射注解剥离至 infrastructure 侧 HrReminderPO，字段与 Jackson 契约键逐字不变）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
public class HrReminder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 提醒类型：birthday / anniversary / regular / contract / certificate / retire */
    private String kind;

    /** 关联员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 员工姓名（冗余展示） */
    private String userName;

    /** 到期/触发日期 yyyy-MM-dd */
    private LocalDate dueDate;

    /** 提醒内容（契约 text 字段映射此列） */
    // B4-T4：@JsonProperty("text") 对齐 core.ts HrReminder.text 契约键（content→text 出参别名）。
    @JsonProperty("text")
    private String content;

    /** 是否已处理 */
    private Boolean handled;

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
