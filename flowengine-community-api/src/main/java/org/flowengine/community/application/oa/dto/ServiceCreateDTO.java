package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 服务创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "服务创建DTO")
public class ServiceCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "服务名称不能为空")
    @Schema(description = "服务名称")
    private String name;

    @Schema(description = "服务描述")
    private String description;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "服务类型")
    private String type;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "折扣价格")
    private BigDecimal discountPrice;

    @Schema(description = "免费试用天数")
    private Integer freeTrialDays;

    @Schema(description = "是否免费")
    private Boolean isFree;

    @Schema(description = "是否推荐")
    private Boolean isRecommend;

    @Schema(description = "是否热门")
    private Boolean isHot;

    @Schema(description = "是否最新")
    private Boolean isNew;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "版本")
    private String version;

    @Schema(description = "更新周期")
    private String updateCycle;

    @Schema(description = "文档URL")
    private String documentationUrl;

    @Schema(description = "演示URL")
    private String demoUrl;

    @Schema(description = "API文档URL")
    private String apiDocsUrl;

    @Schema(description = "是否支持24小时")
    private Boolean support24h;

    @Schema(description = "支持方式")
    private String supportWay;

    @Schema(description = "服务协议")
    private String serviceAgreement;

    @Schema(description = "隐私政策")
    private String privacyPolicy;

    @Schema(description = "SLA协议")
    private String slaAgreement;

    @Schema(description = "安全证书")
    private String securityCert;

    @Schema(description = "API数量")
    private Integer apiCount;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "简称")
    private String shortName;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "等级")
    private String level;

    @Schema(description = "供应商")
    private String provider;

    @Schema(description = "联系人")
    private String contactUser;

    @Schema(description = "联系电话")
    private String contactPhone;

    @Schema(description = "联系邮箱")
    private String contactEmail;

    @Schema(description = "服务URL")
    private String serviceUrl;

    @Schema(description = "移动端URL")
    private String mobileUrl;

    @Schema(description = "图标URL")
    private String iconUrl;

    @Schema(description = "Logo URL")
    private String logoUrl;

    @Schema(description = "截图")
    private List<String> screenshots;

    @Schema(description = "标签")
    private List<String> tags;
}
