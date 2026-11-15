package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 启动验收入参（契约 02 卷 §2.5 POST /partner/sample/start，真源 demo/sample.ts startTesting）。
 *
 * <p>动作入参不带 version（与 PartnerInvoiceMatchCmd 同口径）。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerSampleStartCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 送检记录 id（必带） */
    private Long id;
    /** 验收人姓名（必填，不得与送检人相同——不相容职务分离） */
    private String inspector;
}