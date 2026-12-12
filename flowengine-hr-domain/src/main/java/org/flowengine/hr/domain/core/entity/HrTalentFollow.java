package org.flowengine.hr.domain.core.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 人才库跟进记录（表 hr_talent_follow，V20261117_01）。
 * 契约 time/text/by 字段映射 follow_time/content/follow_by 列（保留字规避）。
 *
 * <p>纯 POJO（M4 H1：表映射注解剥离至 infrastructure 侧 HrTalentFollowPO，字段与 Jackson 契约键逐字不变）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
public class HrTalentFollow implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属人才 hr_talent.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long talentId;

    /** 跟进时间（契约 time 字段映射此列） */
    // B4-T4：@JsonProperty 对齐 core.ts HrTalent.follows[] 的 time/text/by 契约键（保留字改名出参别名）。
    @JsonProperty("time")
    private LocalDateTime followTime;

    /** 跟进内容（契约 text 字段映射此列） */
    @JsonProperty("text")
    private String content;

    /** 跟进人姓名（契约 by 字段映射此列） */
    @JsonProperty("by")
    private String followBy;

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
