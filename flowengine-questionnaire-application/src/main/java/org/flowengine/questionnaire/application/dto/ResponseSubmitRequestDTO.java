package org.flowengine.questionnaire.application.dto;

import lombok.Data;

/**
 * 问卷响应提交请求DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class ResponseSubmitRequestDTO {

    /**
     * 问卷ID
     */
    private String questionnaireId;

    /**
     * 是否匿名提交
     */
    private Boolean anonymous = false;

    /**
     * 答题列表
     */
    private java.util.List<AnswerRequestDTO> answers;

    /**
     * IP地址
     */
    private String ipAddress;
}
