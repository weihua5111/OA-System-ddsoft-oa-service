package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 业务专题VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务专题VO")
public class BusinessSpecialVO {

    @Schema(description = "专题ID")
    private Long id;

    @Schema(description = "专题编码")
    private String specialCode;

    @Schema(description = "专题名称")
    private String specialName;

    @Schema(description = "专题类型")
    private String specialType;

    @Schema(description = "专题图标")
    private String icon;

    @Schema(description = "封面图")
    private String coverImage;

    @Schema(description = "专题描述")
    private String description;

    @Schema(description = "业务配置")
    private Map<String, Object> businessConfig;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status;

    @Schema(description = "组合数量")
    private Integer portfolioCount;

    @Schema(description = "是否需要登录")
    private Integer requireLogin;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "备注")
    private String remark;
}
