package org.flowengine.admin.application.business.special.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专题轮播图保存 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "专题轮播图保存DTO")
public class SpecialBannerSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "轮播图ID（编辑时必填）")
    private String id;

    @Schema(description = "轮播图标题", required = true)
    @NotBlank(message = "轮播图标题不能为空")
    @Size(max = 100, message = "标题不能超过100个字符")
    private String title;

    @Schema(description = "轮播图图片URL", required = true)
    @NotBlank(message = "轮播图不能为空")
    private String imageUrl;

    @Schema(description = "跳转链接")
    private String linkUrl;

    @Schema(description = "关联专题ID")
    private String specialId;

    @Schema(description = "关联专题类型")
    private String specialType;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "显示位置: index-首页, detail-详情页")
    private String position;

    @Schema(description = "状态: 1-启用 0-禁用")
    private String status;

    @Schema(description = "跳转类型: none-无跳转, internal-内部链接, external-外部链接, special-专题")
    private String linkType;

    @Schema(description = "打开方式: _self-当前窗口, _blank-新窗口")
    private String target;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "备注")
    @Size(max = 500, message = "备注不能超过500个字符")
    private String remark;
}
