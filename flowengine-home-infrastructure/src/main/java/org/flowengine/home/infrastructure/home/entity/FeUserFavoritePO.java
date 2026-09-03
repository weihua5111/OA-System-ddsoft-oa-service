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
 * 用户收藏持久化对象。
 *
 * <p>归属基础设施层（Infrastructure），与表 {@code fe_user_favorite} 一一对应。
 * 注意先前 Entity/PO 字段不一致（Entity 用了 userId/favoriteUserId，PO 用了 favoriteType/favoriteUrl 等），本类按
 * 当前 fe_user_favorite 表实际列名收敛到唯一的字段集合。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Data
@TableName("fe_user_favorite")
public class FeUserFavoritePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 收藏者用户 ID */
    private String userId;

    /** 被收藏用户 ID */
    private String favoriteUserId;

    /** 被收藏用户名称（写入时冗余存储便于前端展示，避免 N+1） */
    private String favoriteUserName;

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
