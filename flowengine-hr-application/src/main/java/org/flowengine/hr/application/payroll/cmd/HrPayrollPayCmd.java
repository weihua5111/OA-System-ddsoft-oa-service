package org.flowengine.hr.application.payroll.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;

/**
 * 发放登记入参（前端 payroll-effects.ts payRun L457 签名：runId/paidTime/voucher）。
 * 20261117-chenweihua：paidTime 空串=服务端当前时刻（前端 localTimestamp 兜底同口径），
 * 非空须为 yyyy-MM-dd HH:mm[:ss]（normalizeDatetime 口径）；voucher 为 FR-PAY-08 凭证附件
 * JSON 整块（[{name,url}]，JsonBlock 桥接：前端发数组/对象收敛 compact 文本，字符串透传）。
 */
@Data
public class HrPayrollPayCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 发放时刻 yyyy-MM-dd HH:mm[:ss]（空=当前时刻） */
    private String paidTime;

    /** 发放凭证附件 JSON 整块（[{name,url}]；可空） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String voucher;
}