package org.flowengine.hr.domain.attendance.entity;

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
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 假期余额账本（表 hr_leave_balance_log，V20261117_04）。
 * 20261117-chenweihua：只写不改：端口刻意不提供 update/delete（照 B0 log 口径）；
 * 契约 time 字段映射 log_time 列（time 为 SQL 类型名，COMMENT 注明）；
 * amount 发生额恒正数（天），方向由 kind 表达；grant 合计=quota、deduct 合计=used 可对账。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_leave_balance_log")
public class HrLeaveBalanceLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属余额 hr_leave_balance.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long balanceId;

    /** 账目类型：grant 发放 / deduct 扣减 / freeze 冻结 / unfreeze 解冻 / settle 结算 */
    private String kind;

    /** 发生额（天，正数；方向由 kind 表达） */
    private BigDecimal amount;

    /** 发生时刻（契约 time 字段映射此列，time 为 SQL 类型名） */
    // 20261117-chenweihua B4-T4：@JsonProperty("time") 对齐 attendance.ts HrLeaveBalanceLog.time 契约键（保留字改名出参别名）。
    @JsonProperty("time")
    private LocalDateTime logTime;

    /** 来源单据标识（hr_att_request.id；历史结转无单据可溯则空） */
    private String sourceDoc;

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

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
