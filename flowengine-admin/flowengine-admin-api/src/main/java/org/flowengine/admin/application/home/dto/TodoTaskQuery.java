package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 待办任务查询参数
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "待办任务查询参数")
public class TodoTaskQuery {

    @Schema(description = "页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "紧急程度筛选: all-全部, urgent-紧急, normal-一般, timeout-超时")
    private String urgency = "all";
}
