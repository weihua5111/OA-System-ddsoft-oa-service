package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 待办统计数据DTO
 * 对应前端 BacklogPanel 组件
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "待办统计数据DTO")
public class BacklogStatsDTO {

    @Schema(description = "待办数量（需要我处理的）")
    private Integer doNum;

    @Schema(description = "已办数量（我处理过的）")
    private Integer dealNum;

    @Schema(description = "待阅数量（抄送给我的）")
    private Integer ccMyNum;
}
