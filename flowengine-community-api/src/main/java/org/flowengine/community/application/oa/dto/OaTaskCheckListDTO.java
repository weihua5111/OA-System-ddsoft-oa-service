package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务检查项 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "任务检查项DTO")
public class OaTaskCheckListDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "检查项ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "检查项内容")
    private String content;

    @Schema(description = "是否完成")
    private Boolean isDone;

    @Schema(description = "排序")
    private Integer sort;
}
