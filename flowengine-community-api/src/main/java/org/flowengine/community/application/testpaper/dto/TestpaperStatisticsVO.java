package org.flowengine.community.application.testpaper.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 试卷统计 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "试卷统计VO")
public class TestpaperStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "试卷ID")
    private Long testpaperId;

    @Schema(description = "试卷名称")
    private String testpaperName;

    @Schema(description = "参加人数")
    private Integer participantCount;

    @Schema(description = "平均分")
    private Double averageScore;

    @Schema(description = "最高分")
    private Integer maxScore;

    @Schema(description = "最低分")
    private Integer minScore;

    @Schema(description = "及格率")
    private Double passingRate;

    @Schema(description = "优秀率（90分以上）")
    private Double excellentRate;
}
