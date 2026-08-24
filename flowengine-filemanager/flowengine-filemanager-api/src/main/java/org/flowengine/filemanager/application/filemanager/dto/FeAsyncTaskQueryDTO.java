package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260328-陈伟华-异步任务查询 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "异步任务查询")
public record FeAsyncTaskQueryDTO(
    @Schema(description = "任务类型")
    String taskType,

    @Schema(description = "任务状态")
    String status,

    @Positive(message = "页码必须为正数")
    @Schema(description = "页码")
    Integer pageNo,

    @Positive(message = "每页条数必须为正数")
    @Schema(description = "每页条数")
    Integer pageSize
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 默认构造函数，设置默认值
     */
    public FeAsyncTaskQueryDTO {
        if (pageNo == null || pageNo < 1) pageNo = 1;
        if (pageSize == null || pageSize < 1) pageSize = 10;
    }
}
