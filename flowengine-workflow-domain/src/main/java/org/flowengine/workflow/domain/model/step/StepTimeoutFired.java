package org.flowengine.workflow.domain.model.step;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 步骤超时附加操作触发记录（幂等标记）领域模型。
 * <p>
 * 与 {@code StepTimeoutFiredPO} 字段集差分=0（instId/stepId/stepName/receiveTime/
 * limitTime/firedAt 六字段逐一对应），AD-002 第十二批随 StepTimeoutFiredRepository
 * 端口化引入。候选扫描行只回填前五个字段，firedAt 仅插入侧由存储端写入。
 */
@Data
public class StepTimeoutFired {

    private String instId;

    private String stepId;

    private String stepName;

    /** 步骤接收时间（候选扫描用） */
    private LocalDateTime receiveTime;

    /** 限办小时数（候选扫描用） */
    private Integer limitTime;

    private LocalDateTime firedAt;
}
