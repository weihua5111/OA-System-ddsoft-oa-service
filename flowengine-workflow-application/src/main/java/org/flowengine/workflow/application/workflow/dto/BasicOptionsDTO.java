package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Tab1: 基本属性 - 基本选项 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "基本选项配置")
public class BasicOptionsDTO {
    private Boolean showQuick;
    private Boolean showAgree;
    private Boolean showEvaluate;
    private Boolean showFeedbackTime;
    private Boolean enableNotice;
    private Boolean showCustomLabel;
    private Boolean showProcessStepChart;
    private Boolean showPublicAtt;
    private Boolean showOpinionEdit;
    private Boolean backUpOpinionAbled;
    private Boolean showRelatedData;
    private Boolean showAutographPhoto;
    private Boolean showStartTime;
    private Boolean showConsumeTime;
    private Boolean showEditDelOption;
    private Boolean opinionPosition;
    private Boolean userSelectInDetail;
    private Boolean requiredOption;
    private Boolean requiredOpinion;
    private Boolean agreeRequired;
    private Boolean disagreeRequired;
    private String menuTypeId;
    private String pcStepShowPosition;
    private String pcStepShowStyle;
    private String opinionStyle;
    private String opinionName;
    private String opinionTip;
    private String evaluateName;
    private String feedbackCopywriting;
    private String noticeTime;
    private String noticeExpression;
    private String timeOutNoticeExpression;
    private Map<String, Object> autoUser;
    private Map<String, Object> timeOutFeedbackUser;
}
