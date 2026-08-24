package org.flowengine.community.application.oa.topic.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 专题视图对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "专题视图对象")
public class TopicVO {

    @Schema(description = "专题ID")
    private String id;

    @Schema(description = "专题标题")
    private String title;

    @Schema(description = "专题摘要")
    private String summary;

    @Schema(description = "专题内容")
    private String content;

    @Schema(description = "专题类型: application/work/service")
    private String type;

    @Schema(description = "封面图片URL")
    private String coverImage;

    @Schema(description = "专题状态: draft/published/archived")
    private String status;

    @Schema(description = "浏览量")
    private Integer viewCount;

    @Schema(description = "发布时间")
    private LocalDateTime publishTime;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}