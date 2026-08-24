package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 已办任务查询参数
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "已办任务查询参数")
public class DoneTaskQuery {

    @Schema(description = "页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;
}
