package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 流程统计数据DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "流程统计数据DTO")
public class FlowReportDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "待办总数")
    private Integer todoCount;

    @Schema(description = "已办总数")
    private Integer doneCount;

    @Schema(description = "我发起的总数")
    private Integer myStartCount;

    @Schema(description = "已归档总数")
    private Integer archivedCount;

    @Schema(description = "按时完成数")
    private Integer onTimeCount;

    @Schema(description = "逾期完成数")
    private Integer overdueCount;

    @Schema(description = "按时完成率(%)")
    private Double onTimeRate;

    @Schema(description = "平均处理时长(小时)")
    private Double avgProcessHours;

    @Schema(description = "分类统计")
    private List<CategoryStatDTO> categoryStats;

    @Data
    @Schema(description = "分类统计项")
    public static class CategoryStatDTO implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "分类名称")
        private String categoryName;

        @Schema(description = "数量")
        private Integer count;

        @Schema(description = "占比(%)")
        private Double percentage;
    }
}
