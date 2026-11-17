package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 发起退出入参（契约 05 卷 §5.8 POST /partner/exit，真源 demo/exit.ts ExitInput）。
 * 20261116-chenweihua：partnerId/type/reason/initiator/retainStrategy；缺省 status=draft，编号后端生成。
 */
@Data
@Accessors(chain = true)
public class PartnerExitCreateCmd {

    /** 退出方伙伴主档 id（必填） */
    private Long partnerId;

    /** 退出类型 exit_type：voluntary/involuntary（必填） */
    private String type;

    /** 退出原因（必填） */
    private String reason;

    /** 发起人（必填） */
    private String initiator;

    /** 关系保留策略 retain_strategy：archive/blacklist/reactivate（必填） */
    private String retainStrategy;
}