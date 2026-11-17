package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 变更实施入参（契约 05 卷 §5.9 POST /partner/change/{id}/implement，真源 demo/change.ts ImplementInput）。
 * 20261116-chenweihua：effectiveDate/implementNote/operator 必填；operator 只校验不落库（ChangeRequest 无 operator 字段）。
 */
@Data
@Accessors(chain = true)
public class PartnerChangeImplementCmd {

    /** 生效日期（必填）yyyy-MM-dd */
    private String effectiveDate;

    /** 实施说明（必填） */
    private String implementNote;

    /** 实施人（必填，只校验不落库） */
    private String operator;
}
