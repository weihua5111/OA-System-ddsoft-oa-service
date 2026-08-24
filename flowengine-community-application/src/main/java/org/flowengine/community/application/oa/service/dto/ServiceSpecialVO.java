package org.flowengine.community.application.oa.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务专题视图对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "服务专题视图对象")
public class ServiceSpecialVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "专题ID")
    private String id;

    @Schema(description = "服务ID")
    private String serviceId;

    @Schema(description = "专题名称")
    private String specialName;

    @Schema(description = "综合名称/栏目名称")
    private String comprehensiveName;

    @Schema(description = "综合栏目ID")
    private Long comprehensiveColumnId;

    @Schema(description = "综合栏目名称")
    private String comprehensiveColumnName;

    @Schema(description = "综合类型")
    private String comprehensiveType;

    @Schema(description = "综合类型名称")
    private String comprehensiveTypeName;

    @Schema(description = "综合图片")
    private String comprehensiveImage;

    @Schema(description = "是否展示右侧: 0-否 1-是")
    private Integer showRight;

    @Schema(description = "头部标题")
    private String headTitle;

    @Schema(description = "头部颜色")
    private String headColor;

    @Schema(description = "头部宽度")
    private String headWidth;

    @Schema(description = "头部高度")
    private String headHeight;

    @Schema(description = "头部图片")
    private String headImage;

    @Schema(description = "头部内容")
    private String headContent;

    @Schema(description = "头部类型")
    private String headType;

    @Schema(description = "头部背景类型")
    private String headBackgroundType;

    @Schema(description = "头部渐变")
    private String headGradient;

    @Schema(description = "Tab类型")
    private String tabType;

    @Schema(description = "右侧类型")
    private String rightType;

    @Schema(description = "背景类型")
    private String backgroundType;

    @Schema(description = "渐变")
    private String gradient;

    @Schema(description = "用户列表(JSON)")
    private String userList;

    @Schema(description = "部门列表(JSON)")
    private String deptList;

    @Schema(description = "角色列表(JSON)")
    private String roleList;

    @Schema(description = "租户ID")
    private Long tenantId;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "状态: 0-禁用 1-启用")
    private Integer status;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}