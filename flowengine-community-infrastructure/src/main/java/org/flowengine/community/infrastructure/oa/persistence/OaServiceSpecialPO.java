package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Delegate;

/**
 * OA服务专题PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_service_special")
@KeySequence("fe_oa_service_special_seq")
public class OaServiceSpecialPO extends OaBasePO {

    @TableField("service_id")
    private String serviceId;

    @TableField("special_name")
    private String specialName;

    @TableField("sort")
    private Integer sort;

    @TableField("status")
    private Integer status;

    // 专题配置字段
    @TableField("comprehensive_name")
    private String comprehensiveName;

    @TableField("comprehensive_column_id")
    private Long comprehensiveColumnId;

    @TableField("comprehensive_column_name")
    private String comprehensiveColumnName;

    @TableField("comprehensive_type")
    private String comprehensiveType;

    @TableField("comprehensive_type_name")
    private String comprehensiveTypeName;

    @TableField("comprehensive_image")
    private String comprehensiveImage;

    @TableField("show_right")
    private Integer showRight;

    @TableField("head_title")
    private String headTitle;

    @TableField("head_color")
    private String headColor;

    @TableField("head_width")
    private String headWidth;

    @TableField("head_height")
    private String headHeight;

    @TableField("head_image")
    private String headImage;

    @TableField("head_content")
    private String headContent;

    @TableField("head_type")
    private String headType;

    @TableField("head_background_type")
    private String headBackgroundType;

    @TableField("head_gradient")
    private String headGradient;

    @TableField("tab_type")
    private String tabType;

    @TableField("right_type")
    private String rightType;

    @TableField("background_type")
    private String backgroundType;

    @TableField("gradient")
    private String gradient;

    @TableField("user_list")
    private String userList;

    @TableField("dept_list")
    private String deptList;

    @TableField("role_list")
    private String roleList;

    @TableField("tenant_id")
    private Long tenantId;
}
