package org.flowengine.community.application.oa.topic.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建专题栏目命令
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "创建专题栏目命令")
public class TopicCreateDTO {

    @NotBlank(message = "栏目名称不能为空")
    @Size(max = 50, message = "栏目名称长度不能超过50")
    @Schema(description = "栏目名称")
    private String name;

    @NotBlank(message = "栏目编码不能为空")
    @Size(max = 30, message = "栏目编码长度不能超过30")
    @Schema(description = "栏目编码")
    private String code;

    @Size(max = 200, message = "栏目描述长度不能超过200")
    @Schema(description = "栏目描述")
    private String description;

    @Schema(description = "排序")
    private Integer sort = 0;
}