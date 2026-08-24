package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 问卷创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问卷创建DTO")
public class QuestionnaireCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "问卷标题")
    @NotBlank(message = "问卷标题不能为空")
    @Size(max = 200, message = "问卷标题长度不能超过200个字符")
    private String title;

    @Schema(description = "问卷描述")
    @Size(max = 2000, message = "问卷描述长度不能超过2000个字符")
    private String description;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "是否匿名:0-否,1-是", example = "0")
    private String isAnonymous;

    @Schema(description = "是否允许多选:0-否,1-是", example = "0")
    private String allowMultiple;

    @Schema(description = "问题列表")
    @Valid
    private List<QuestionDTO> questions;
}
