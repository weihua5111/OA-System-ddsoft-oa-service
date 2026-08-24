package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 流程操作日志领域模型
 */
@Data
@Builder
public class ProcessOperateLog {

    private Long id;
    private String processInstanceId;
    private String stepInstanceId;
    private String taskId;
    private String operator;
    private String action;
    private String comment;
    private String beforeStatus;
    private String afterStatus;
    private LocalDateTime operateTime;
    private String ipAddress;
    private String userAgent;
    private Map<String, Object> extraData;
}
