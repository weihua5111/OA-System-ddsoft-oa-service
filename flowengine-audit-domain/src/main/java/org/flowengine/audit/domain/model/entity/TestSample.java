package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 控制测试样本：抽样单元、证据与结果（通过 / 偏差 / 不适用）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class TestSample extends AuditEntity {

    private String testId;

    private String sampleNo;

    private String sampleDesc;

    private String evidenceId;

    private String result;

    private String exceptionNote;

    private LocalDateTime sampledAt;
}
