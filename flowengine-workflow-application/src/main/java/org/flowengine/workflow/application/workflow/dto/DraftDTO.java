package org.flowengine.workflow.application.workflow.dto;

import lombok.Data;

/**
 * 草稿信息DTO
 * 用于返回草稿详情
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class DraftDTO {

    private String draftId;
    private String procKey;
    private String procId;
    private String procName;
    private String title;
    private String formData;
    private String starter;
    private String starterName;
    private String urgency;
    private String businessType;
    private String businessKey;
    private String extendData;
    private String createTime;
    private String updateTime;
    private Integer delFlag;
}
