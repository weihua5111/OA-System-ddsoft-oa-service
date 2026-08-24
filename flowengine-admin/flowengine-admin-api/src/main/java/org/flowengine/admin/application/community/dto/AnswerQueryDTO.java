package org.flowengine.admin.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 问卷答案分页查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问卷答案分页查询DTO")
public class AnswerQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码", example = "1")
    private Integer pageNo = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "问卷ID")
    private Long questionnaireId;
}
