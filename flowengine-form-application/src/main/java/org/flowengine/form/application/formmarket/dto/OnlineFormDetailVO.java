package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 在线表单详情VO
 */
@Data
@Schema(description = "在线表单详情VO")
public class OnlineFormDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "表单ID")
    private String id;

    @Schema(description = "表单名称")
    private String name;

    @Schema(description = "表单描述")
    private String description;

    @Schema(description = "封面图")
    private String coverImage;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "发布状态")
    private String publishStatus;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "设计内容(JSON)")
    private String designContent;

    @Schema(description = "Schema内容(JSON)")
    private String schemaContent;

    @Schema(description = "浏览次数")
    private Integer viewCount;

    @Schema(description = "提交次数")
    private Integer submitCount;

    @Schema(description = "标签")
    private String tags;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "发布时间")
    private LocalDateTime publishTime;
}
