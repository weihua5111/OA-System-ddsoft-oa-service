package org.flowengine.questionnaire.application.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 问卷详情响应VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class QuestionnaireDetailVO {

    private String id;
    private String title;
    private String description;
    private String categoryId;
    private String categoryName;
    private String accessFlag;
    private String anonymousFlag;
    private Integer status;
    private String statusName;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
    private Integer responseCount;
    private Boolean topFlag;
    private Boolean eliteFlag;
    private LocalDateTime createTime;
    private String createBy;
    private List<QuestionVO> questions;
}
