package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 专题DTO
 * 对应前端 AffairsTopicPanel 组件
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "专题DTO")
public class TopicDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "专题ID")
    private String id;

    @Schema(description = "专题标题")
    private String title;

    @Schema(description = "专题图标")
    private String icon;

    @Schema(description = "专题颜色")
    private String color;

    @Schema(description = "子项数量")
    private Integer itemCount;

    @Schema(description = "子项列表")
    private List<TopicItemDTO> items;
}
