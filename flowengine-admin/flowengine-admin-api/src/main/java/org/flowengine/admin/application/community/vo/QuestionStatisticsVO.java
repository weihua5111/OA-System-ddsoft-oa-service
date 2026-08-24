package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 问题统计VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问题统计VO")
public class QuestionStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "问题ID")
    private Long questionId;

    @Schema(description = "问题标题")
    private String questionTitle;

    @Schema(description = "问题类型:single-单选,multiple-多选,input-输入")
    private String questionType;

    @Schema(description = "选项统计Map,key为选项文字,value为选择人数")
    private Map<String, Long> optionCounts;
}
