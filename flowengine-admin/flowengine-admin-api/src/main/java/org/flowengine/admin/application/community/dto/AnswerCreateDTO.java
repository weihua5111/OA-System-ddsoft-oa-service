package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 回答创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "回答创建DTO")
public class AnswerCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "回答内容")
    @NotBlank(message = "回答内容不能为空")
    @Size(max = 50000, message = "回答内容长度不能超过50000个字符")
    private String content;
}
