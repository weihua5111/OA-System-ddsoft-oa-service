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
 * 用户收藏分组持久化对象。
 *
 * <p>归属基础设施层（Infrastructure），与表 {@code fe_user_group} 一一对应。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Data
@TableName("fe_user_group")
public class FeUserGroupPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属用户 ID */
    private String userId;

    /** 分组显示名称 */
    private String groupName;

    /** 父分组 ID，未启用多级时默认 "0" 表示顶层 */
    private String parentId;

    /** 排序号，升序展示 */
    private Integer sortOrder;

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
