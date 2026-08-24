package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 抄送任务查询参数
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "抄送任务查询参数")
public class CcTaskQuery {

    @Schema(description = "页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;
}
