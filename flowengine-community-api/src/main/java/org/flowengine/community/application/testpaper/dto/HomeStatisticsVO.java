package org.flowengine.community.application.testpaper.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 首页统计 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "首页统计VO")
public class HomeStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "总试卷数")
    private Integer totalTestpaperCount;

    @Schema(description = "总答题次数")
    private Integer totalAnswerCount;

    @Schema(description = "平均分")
    private Double averageScore;

    @Schema(description = "今日新增")
    private Integer todayNewCount;
}