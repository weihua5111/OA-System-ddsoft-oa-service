package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Tab1: 基本属性 - 意见框配置 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "意见框配置")
public class OpinionConfigDTO {
    private String customOpinionName;
    private String opinionTip;
    private String evaluateName;
    private String feedbackCopywriting;
    private String noticeTime;
    private String noticeExpression;
    private String timeOutNoticeExpression;
    private List<Map<String, Object>> autoUserList;
    private List<Map<String, Object>> timeOutFeedbackUserList;
}
