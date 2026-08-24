package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 我申请查询参数
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "我申请查询参数")
public class MyApplyQuery {

    @Schema(description = "页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "状态筛选: all-全部, running-进行中, completed-已完成, cancelled-已取消")
    private String status = "all";
}
