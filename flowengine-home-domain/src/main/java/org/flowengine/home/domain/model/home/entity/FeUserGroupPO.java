package org.flowengine.home.domain.model.home.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 用户分组 PO
 */
@Data
@TableName("fe_user_group")
public class FeUserGroupPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 分组名称 */
    private String groupName;

    /** 分组图标 */
    private String groupIcon;

    /** 分组类型 */
    private String groupType;

    /** 父分组ID */
    private String parentId;

    /** 排序号 */
    private Integer sortOrder;

    /** 用户ID */
    private String userId;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
