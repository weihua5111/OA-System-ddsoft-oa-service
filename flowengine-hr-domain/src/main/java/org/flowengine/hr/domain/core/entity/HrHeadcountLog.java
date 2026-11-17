package org.flowengine.hr.domain.core.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 编制调整留痕（表 hr_headcount_log，V20261117_01）。
 * 20261117-chenweihua：只写不改：端口刻意不提供 update/delete。createTime 是业务字段「调整时间」，映射 create_time 列。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_headcount_log")
public class HrHeadcountLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属编制 hr_headcount.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long headcountId;

    /** 部门（冗余，编制删除后仍可追溯） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 岗位（冗余） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;

    /** 编制年度（冗余） */
    private Integer year;

    /** 调整前人数 */
    private Integer beforeCount;

    /** 调整后人数 */
    private Integer afterCount;

    /** 调整原因 */
    private String reason;

    /** 操作人姓名（展示用；登录账号在 create_by） */
    private String operator;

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

    /** 调整时间（业务字段，映射 create_time 列） */
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
