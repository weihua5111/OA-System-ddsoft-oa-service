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
 * 分组-用户关联持久化对象。
 *
 * <p>归属基础设施层（Infrastructure），与表 {@code fe_user_group_user} 一一对应。
 * 当前在 Mapper 中主要通过参数绑定写入，{@code insertGroupUser} 使用
 * {@code ON CONFLICT} 适配 PostgreSQL 与 MySQL，保证幂等加入分组。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Data
@TableName("fe_user_group_user")
public class FeUserGroupUserPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 分组 ID，对应 {@code fe_user_group.id} */
    private Long groupId;

    /** 用户 ID */
    private String userId;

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
