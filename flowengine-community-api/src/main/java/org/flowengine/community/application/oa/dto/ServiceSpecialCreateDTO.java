package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 服务专栏创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "服务专栏创建DTO")
public class ServiceSpecialCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "专栏名称不能为空")
    @Schema(description = "专栏名称")
    private String name;

    @Schema(description = "专栏描述")
    private String description;

    @Schema(description = "封面图")
    private String coverUrl;

    @Schema(description = "状态")
    private Integer status;
}
