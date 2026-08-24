package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;

/**
 * 流程实例参与者领域模型
 */
@Data
@Builder
public class ProcessInstanceParticipant {

    private Long id;
    private String processInstanceId;
    private String userId;
    private String participantType;
    private String participantRole;
    private String createTime;
}
