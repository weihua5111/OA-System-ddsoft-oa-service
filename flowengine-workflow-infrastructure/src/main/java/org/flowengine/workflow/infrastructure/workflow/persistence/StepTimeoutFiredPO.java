package org.flowengine.workflow.infrastructure.workflow.persistence;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 步骤超时附加操作触发记录（幂等标记）。
 *
 * <p>对应迁移脚本：script/ddl/postgresql/migrations/V20261130_03__wf_step_timeout_fired.sql
 */
@Data
public class StepTimeoutFiredPO {

    private String instId;

    private String stepId;

    private String stepName;

    /** 步骤接收时间（候选扫描用） */
    private LocalDateTime receiveTime;

    /** 限办小时数（候选扫描用） */
    private Integer limitTime;

    private LocalDateTime firedAt;
}
