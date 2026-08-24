package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260402-应用分类权限持久化对象
 * 对应表: fe_app_classify_permission
 *
 * @author 陈伟华
 */
@Data
@TableName("fe_app_classify_permission")
public class AppClassifyPermissionPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 分类ID */
    @TableField("classify_id")
    private String classifyId;

    /** 权限类型: 1-用户 2-部门 3-角色 */
    @TableField("permission_type")
    private String permissionType;

    /** 目标ID */
    @TableField("target_id")
    private String targetId;

    /** 目标名称 */
    @TableField("target_name")
    private String targetName;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;
}
