package org.flowengine.home.infrastructure.home.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 常用联系人持久化对象。
 *
 * <p>归属基础设施层（Infrastructure），与表 {@code fe_user_often} 一一对应。
 * 表里另外保留了 {@code use_count} 与 {@code last_use_time} 列，
 * 触发频繁联系人提升时由 {@code FeUserOftenRepositoryImpl} 自动递增。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Data
@TableName("fe_user_often")
public class FeUserOftenPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属用户 ID */
    private String userId;

    /** 常用联系人 ID */
    private String oftenUserId;

    /** 常用联系人显示名称 */
    private String oftenUserName;

    /** 被使用次数，用于在常用联系人中排序 */
    private Integer useCount;

    /** 最近一次使用时间 */
    private LocalDateTime lastUseTime;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;
}
