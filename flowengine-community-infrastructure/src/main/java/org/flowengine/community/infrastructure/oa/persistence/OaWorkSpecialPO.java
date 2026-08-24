package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA办事专题PO
 */
@Data
@TableName("fe_oa_work_special")
public class OaWorkSpecialPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("name")
    private String name;

    @TableField("column_id")
    private String columnId;

    @TableField("column_name")
    private String columnName;

    @TableField("type")
    private String type;

    @TableField("type_name")
    private String typeName;

    @TableField("logo")
    private String logo;

    @TableField("image")
    private String image;

    @TableField("default_app")
    private String defaultApp;

    @TableField("application_id")
    private String applicationId;

    @TableField("classification")
    private String classification;

    @TableField("background_type")
    private String backgroundType;

    @TableField("gradient")
    private String gradient;

    @TableField("show_right")
    private String showRight;

    @TableField("menu_id")
    private String menuId;

    @TableField("style")
    private String style;

    @TableField("role_button")
    private String roleButton;

    @TableField("user_list")
    private String userList;

    @TableField("dept_list")
    private String deptList;

    @TableField("role_list")
    private String roleList;

    @TableField("sort")
    private Integer sort;

    @TableField("status")
    private String status;

    @TableField("tenant_id")
    private Long tenantId;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}
