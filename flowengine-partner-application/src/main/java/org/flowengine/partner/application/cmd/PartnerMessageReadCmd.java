package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * 站内信批量标记已读入参（契约 05 卷 §5.9 POST /partner/notify/message/read，真源 demo/notify.ts markRead）。
 * 20261116-chenweihua：ids 待标记的消息主键集合；null/空静默 no-op（不报错）。
 */
@Data
@Accessors(chain = true)
public class PartnerMessageReadCmd {

    /** 待标记已读的消息 id 集合 */
    private List<Long> ids;
}
