package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 取消送检入参（契约 02 卷 §2.5 POST /partner/sample/cancel，真源 demo/sample.ts cancelSample）。
 *
 * <p>仅待验收/验证中记录可取消；操作人与原因必填。动作入参不带 version。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerSampleCancelCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 送检记录 id（必带） */
    private Long id;
    /** 操作人姓名（必填） */
    private String operator;
    /** 取消原因（必填） */
    private String reason;
}