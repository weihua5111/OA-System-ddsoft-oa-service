package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 办事专题 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "办事专题视图对象")
public class WorkSpecialVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "专题ID")
    private String id;

    @Schema(description = "专题名称")
    private String name;

    @Schema(description = "栏目ID")
    private String columnId;

    @Schema(description = "栏目名称")
    private String columnName;

    @Schema(description = "类型")
    private String type;

    @Schema(description = "类型名称")
    private String typeName;

    @Schema(description = "图标")
    private String logo;

    @Schema(description = "图片")
    private String image;

    @Schema(description = "默认应用")
    private String defaultApp;

    @Schema(description = "应用ID")
    private String applicationId;

    @Schema(description = "分类")
    private String classification;

    @Schema(description = "背景类型")
    private String backgroundType;

    @Schema(description = "渐变")
    private String gradient;

    @Schema(description = "是否展示右侧")
    private String showRight;

    @Schema(description = "菜单ID")
    private String menuId;

    @Schema(description = "样式")
    private String style;

    @Schema(description = "角色按钮")
    private String roleButton;

    @Schema(description = "用户列表(JSON)")
    private String userList;

    @Schema(description = "部门列表(JSON)")
    private String deptList;

    @Schema(description = "角色列表(JSON)")
    private String roleList;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建人名称")
    private String createName;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private String updateTime;

    @Schema(description = "路由")
    private String router;
}
