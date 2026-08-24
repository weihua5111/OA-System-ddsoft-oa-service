package org.flowengine.questionnaire.application.dto;

import lombok.Data;

/**
 * 问卷查询DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class QuestionnaireQueryDTO {

    private Integer pageNum = 1;
    private Integer pageSize = 10;
    private String title;
    private String categoryId;
    private Integer status;
    private String beginDate;
    private String endDate;
}
