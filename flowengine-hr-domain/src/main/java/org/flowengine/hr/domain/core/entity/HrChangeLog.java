package org.flowengine.hr.domain.core.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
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
 * 人事变更留痕（表 hr_change_log，V20261117_01）。
 * 20261117-chenweihua：只写不改（禁止 UPDATE/DELETE）：端口刻意不提供 update/delete。createTime 是业务字段「变更时间」（契约 time 字段映射 create_time 列，照 partner follow 口径）。beforeValue/afterValue 敏感字段写入侧掩码。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_change_log")
public class HrChangeLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 实体类型（employee / onboarding / contract 等） */
    private String entity;

    /** 实体 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long entityId;

    /** 实体名称（冗余展示） */
    private String entityName;

    /** 变更字段名 */
    private String field;

    /** 变更前值（契约 before 字段，避开保留字；敏感字段写入侧掩码） */
    // 20261117-chenweihua B4-T4：@JsonProperty("before")/("after") 对齐 core.ts HrChangeLog.before/after 契约键。
    @JsonProperty("before")
    private String beforeValue;

    /** 变更后值（契约 after 字段） */
    @JsonProperty("after")
    private String afterValue;

    /** 来源单据标识（单号/id） */
    private String sourceDoc;

    /** 操作人姓名（展示用；登录账号在 create_by） */
    private String operator;

    /** 操作来源 IP */
    private String ip;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 内部乐观锁列：只写不改，无对外修改路径，不暴露 */
    @JsonIgnore
    private Integer revision;

    @JsonIgnore
    private String createBy;

    /** 变更时间（契约 time 字段映射 create_time 列，照 partner follow 口径） */
    // 20261117-chenweihua B4-T4：@JsonProperty("time") 对齐 core.ts HrChangeLog.time 契约键
    // （change-log.vue l.time.slice 消费；createTime 公共列在此资源即业务「变更时间」，出参别名 time）。
    @JsonProperty("time")
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
