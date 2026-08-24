package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议统计VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议统计VO")
public class MeetingStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "统计数据列表")
    private List<StatusCount> statistics;

    @Schema(description = "未开始数量")
    private Integer notStarted;

    @Schema(description = "即将开始数量")
    private Integer starting;

    @Schema(description = "进行中数量")
    private Integer ongoing;

    @Schema(description = "已完成数量")
    private Integer completed;

    @Schema(description = "总数量")
    private Integer total;

    @Data
    public static class StatusCount implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "状态")
        private String status;

        @Schema(description = "状态名称")
        private String statusName;

        @Schema(description = "数量")
        private Integer count;
    }
}
