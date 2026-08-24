package org.flowengine.community.application.oa.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 创建平台命令
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "创建平台命令")
public class PlatformCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "平台ID(更新时传入)")
    private String id;

    @NotBlank(message = "平台名称不能为空")
    @Size(max = 100, message = "平台名称长度不能超过100")
    @Schema(description = "平台名称")
    private String platformName;

    @NotBlank(message = "平台编码不能为空")
    @Size(max = 50, message = "平台编码长度不能超过50")
    @Schema(description = "平台编码")
    private String platformCode;

    @Schema(description = "平台编号")
    private String platformNo;

    @Schema(description = "封面URL")
    private String coverUrl;

    @Size(max = 500, message = "描述长度不能超过500")
    @Schema(description = "描述")
    private String description;

    @Schema(description = "详情内容")
    private String content;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "平台类型")
    private String type;

    @Schema(description = "平台级别")
    private String level;

    @Schema(description = "域名")
    private String domain;

    @Schema(description = "内网域名")
    private String internalDomain;

    @Schema(description = "外网域名")
    private String externalDomain;

    @Schema(description = "图标URL")
    private String iconUrl;

    @Schema(description = "Logo URL")
    private String logoUrl;

    @Schema(description = "截图(JSON)")
    private String screenshots;

    @Schema(description = "供应商/厂商")
    private String provider;

    @Schema(description = "负责人部门ID")
    private String ownerDeptId;

    @Schema(description = "负责人用户ID")
    private String ownerUserId;

    @Schema(description = "联系人")
    private String contactUser;

    @Schema(description = "联系人电话")
    private String contactPhone;

    @Schema(description = "联系人邮箱")
    private String contactEmail;

    @Schema(description = "技术栈")
    private String techStack;

    @Schema(description = "部署方式")
    private String deployMode;

    @Schema(description = "环境类型")
    private String envType;

    @Schema(description = "接入类型")
    private String accessType;

    @Schema(description = "认证方式")
    private String authType;

    @Schema(description = "是否免费: 0-否 1-是")
    private Integer isFree;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "是否推荐: 0-否 1-是")
    private Integer isRecommend;

    @Schema(description = "是否热门: 0-否 1-是")
    private Integer isHot;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "版本号")
    private String version;

    @Schema(description = "可用率")
    private BigDecimal uptimeRate;

    @Schema(description = "文档地址")
    private String documentationUrl;

    @Schema(description = "API文档地址")
    private String apiDocsUrl;
}