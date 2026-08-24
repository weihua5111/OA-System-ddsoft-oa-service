package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 问题详情DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问题详情DTO")
public class QuestionDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "问题ID用于更新时传入")
    private Long questionId;

    @Schema(description = "问题类型:single-单选,multiple-多选,input-输入")
    @NotBlank(message = "问题类型不能为空")
    @Pattern(regexp = "^(single|multiple|input)$", message = "问题类型格式错误,可选值:single,multiple,input")
    private String questionType;

    @Schema(description = "问题标题")
    @NotBlank(message = "问题标题不能为空")
    private String questionTitle;

    @Schema(description = "选项列表")
    private List<String> options;

    @Schema(description = "是否必填:0-否,1-是", example = "1")
    private String isRequired;
}
