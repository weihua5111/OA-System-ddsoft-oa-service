package org.flowengine.workflow.domain.model.workflow;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 流程草稿领域模型
 * 
 * 开发时间：2026-09-04
 * 职责：表示流程草稿的领域概念
 */
@Data
@Builder
public class Draft {

    private Long id;
    private String draftId;
    private String procKey;
    private String procId;
    private String procName;
    private String title;
    private String formData;
    private String starter;
    private String urgency;
    private String businessType;
    private String businessKey;
    private String extendData;
    private Long tenantId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public boolean isDeleted() {
        return delFlag != null && delFlag == 1;
    }

    public void markAsDeleted() {
        this.delFlag = 1;
        this.updateTime = LocalDateTime.now();
    }

    public void markAsRestored() {
        this.delFlag = 0;
        this.updateTime = LocalDateTime.now();
    }
}
