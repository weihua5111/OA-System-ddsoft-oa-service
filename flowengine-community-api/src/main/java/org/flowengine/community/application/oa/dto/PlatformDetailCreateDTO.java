package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 平台详情创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "平台详情创建DTO")
public class PlatformDetailCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "平台ID")
    private Long platformId;

    @Schema(description = "详情类型")
    private String detailType;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "详情内容")
    private String content;

    @Schema(description = "排序号")
    private Integer sort;
}
