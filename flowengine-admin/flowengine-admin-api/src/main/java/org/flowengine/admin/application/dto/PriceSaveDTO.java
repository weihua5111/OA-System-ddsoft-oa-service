package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格保存/更新 DTO
 */
@Data
@Schema(description = "价格保存/更新DTO")
public class PriceSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "价格ID，更新时传入")
    private String priceId;

    @NotBlank(message = "价格名称不能为空")
    @Size(min = 1, max = 200, message = "价格名称长度必须在1-200之间")
    @Schema(description = "价格名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @NotBlank(message = "请选择产品")
    @Schema(description = "选中产品ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private String selectedProductId;

    @NotBlank(message = "请选择版本")
    @Schema(description = "选中版本ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private String selectedVersionId;

    @Schema(description = "选中版本名称")
    private String selectedVersionName;

    @Schema(description = "规格参数 JSON")
    private String specifications;

    @Schema(description = "规格参数内容")
    private String specificationsContent;

    @Schema(description = "版本价格")
    private BigDecimal selectedVersionPrice;

    @Schema(description = "允许购物车购买")
    private Boolean shoppingCart = true;

    @Schema(description = "允许立即购买")
    private Boolean buyNow = true;

    @Schema(description = "独立图片")
    private Boolean independentImage = false;

    @Schema(description = "用户系数 JSON数组")
    private String userCoefficient;

    @Schema(description = "退款天数")
    private Integer refundDays;

    @Schema(description = "支付通知邮箱")
    private String paymentNotificationEmail;

    @Schema(description = "产品参数 JSON")
    private String params;

    @Schema(description = "文案内容 JSON")
    private String copywriting;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "预览图片 JSON数组")
    private String previewImages;

    @Schema(description = "租户ID")
    private Long tenantId;
}
