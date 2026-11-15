package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 取消询价单入参（契约 02 卷 §2.2）：已定标禁止直接取消，原因必填并追加到 remark。
 */
@Data
public class PartnerRfqCancelCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long rfqId;
    /** 取消原因（必填） */
    private String reason;
}