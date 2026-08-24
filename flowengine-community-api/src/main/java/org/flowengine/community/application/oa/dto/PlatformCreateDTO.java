package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 平台创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "平台创建DTO")
public class PlatformCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "平台名称不能为空")
    @Schema(description = "平台名称")
    private String name;

    @Schema(description = "平台简称")
    private String shortName;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "平台类型")
    private String type;

    @Schema(description = "等级")
    private String level;

    @Schema(description = "域名")
    private String domain;

    @Schema(description = "内网域名")
    private String internalDomain;

    @Schema(description = "外网域名")
    private String externalDomain;

    @Schema(description = "平台描述")
    private String description;

    @Schema(description = "图标URL")
    private String iconUrl;

    @Schema(description = "Logo URL")
    private String logoUrl;

    @Schema(description = "截图列表")
    private List<String> screenshots;

    @Schema(description = "供应商")
    private String provider;

    @Schema(description = "归属部门ID")
    private Long ownerDeptId;

    @Schema(description = "归属部门名称")
    private String ownerDeptName;

    @Schema(description = "归属用户ID")
    private Long ownerUserId;

    @Schema(description = "归属用户名称")
    private String ownerUserName;

    @Schema(description = "联系人")
    private String contactUser;

    @Schema(description = "联系电话")
    private String contactPhone;

    @Schema(description = "联系邮箱")
    private String contactEmail;

    @Schema(description = "技术栈")
    private String techStack;

    @Schema(description = "部署模式")
    private String deployMode;

    @Schema(description = "环境类型")
    private String envType;

    @Schema(description = "访问类型")
    private String accessType;

    @Schema(description = "认证类型")
    private String authType;

    @Schema(description = "是否免费")
    private Integer isFree;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "是否推荐")
    private Integer isRecommend;

    @Schema(description = "是否热门")
    private Integer isHot;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "版本")
    private String version;

    @Schema(description = "可用率")
    private String uptimeRate;

    @Schema(description = "文档URL")
    private String documentationUrl;

    @Schema(description = "API文档URL")
    private String apiDocsUrl;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "状态")
    private Integer status;
}
