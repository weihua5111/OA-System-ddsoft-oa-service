package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 草稿保存请求DTO (record)
 * 用于接收前端保存草稿的请求参数
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DraftSaveRequest {
    private String draftId;
    private String procKey;
    private String procId;
    private String title;
    private String formData;
    private String starter;
    private String urgency;
    private String businessType;
    private String businessKey;
    private String extendData;

    // 20260723-新增：前端 detail.vue savedraft() 传 instId+stepId，需要持久化表单数据到流程实例
    /** 流程实例ID（前端 detail.vue savedraft 必传） */
    private String instId;
    /** 当前步骤ID（前端 detail.vue savedraft 必传） */
    private String stepId;
    /** 自动保存标识（true=自动暂存，false=手动暂存） */
    private Boolean autoSave;

    /**
     * 验证必填字段
     */
    public boolean isValid() {
        return procKey != null && !procKey.isBlank()
                && starter != null && !starter.isBlank();
    }

    /**
     * 获取草稿唯一标识，没有则生成新的
     */
    public String resolveDraftId() {
        return draftId != null && !draftId.isBlank() ? draftId : java.util.UUID.randomUUID().toString().replace("-", "");
    }
}
