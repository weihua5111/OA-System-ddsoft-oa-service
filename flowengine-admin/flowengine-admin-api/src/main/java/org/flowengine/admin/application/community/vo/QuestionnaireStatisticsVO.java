package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 问卷统计VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问卷统计VO")
public class QuestionnaireStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "问卷ID")
    private Long questionnaireId;

    @Schema(description = "问卷标题")
    private String title;

    @Schema(description = "答案总数")
    private Integer totalAnswer;

    @Schema(description = "浏览数量")
    private Integer viewCount;

    @Schema(description = "问题统计列表")
    private List<QuestionStatisticsVO> questionStats;
}
