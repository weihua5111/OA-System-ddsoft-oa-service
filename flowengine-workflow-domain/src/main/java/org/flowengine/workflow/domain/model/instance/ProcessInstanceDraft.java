package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * 流程实例草稿领域模型
 * <p>
 * AD-002 第十二批：补齐 createBy/createTime/updateBy/updateTime 与 processDefinitionKey
 * （对应 PO 列 definition_key），与 {@code ProcessInstanceDraftPO} 字段集差分=0，
 * 供 ProcessInstanceDraftRepository 端口逐字段平移转换。
 */
@Data
@Builder
public class ProcessInstanceDraft {

    private Long id;
    /** 对应 PO 列 definition_key（process_definition_key 语义） */
    private String processDefinitionKey;
    private String businessKey;
    private String formData;
    private String draftData;
    private String createUser;
    private Long tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
