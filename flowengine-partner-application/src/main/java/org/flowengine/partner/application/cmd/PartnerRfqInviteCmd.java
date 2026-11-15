package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 邀请供应商入参（契约 02 卷 §2.2）：RFQ 进入报价中，invitedCount = 供应商数。
 */
@Data
public class PartnerRfqInviteCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long rfqId;
    /** 受邀供应商 id 列表（至少一家） */
    private List<Long> partnerIds;
}