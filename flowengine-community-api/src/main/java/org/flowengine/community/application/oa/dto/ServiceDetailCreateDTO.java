package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 服务详情创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "服务详情创建DTO")
public class ServiceDetailCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "服务ID")
    private Long serviceId;

    @Schema(description = "详情标题")
    private String title;

    @Schema(description = "详情内容")
    private String content;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "详情类型")
    private String detailType;
}
