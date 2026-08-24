package org.flowengine.community.application.oa.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务分类视图对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "服务分类视图对象")
public class ServiceCategoryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID")
    private String id;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "父分类ID")
    private String parentId;

    @Schema(description = "分类编码")
    private String code;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "分类颜色")
    private String color;

    @Schema(description = "分类描述/备注")
    private String memo;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "层级")
    private Integer level;

    @Schema(description = "状态: 0-禁用 1-启用")
    private String status;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}