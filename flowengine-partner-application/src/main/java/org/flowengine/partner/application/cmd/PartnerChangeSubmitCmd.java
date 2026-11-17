package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 变更提交入参（契约 05 卷 §5.9 POST /partner/change，真源 demo/change.ts ChangeInput）。
 * 20261116-chenweihua：partnerId/type/category/title/reason/impact/submitter 必填（type/impact 按附录枚举校验，比 demo 严）；
 * fieldName/oldValue/newValue 可空（trim 后空串归 null）。缺省 status=pending、编号后端生成、提交日期当日。
 */
@Data
@Accessors(chain = true)
public class PartnerChangeSubmitCmd {

    /** 关联伙伴主档 id（必填） */
    private Long partnerId;

    /** 变更类型（必填）：info/ecn */
    private String type;

    /** 变更分类（必填）：info→basic/contact/qualification/address；ecn→process/material/drawing/package */
    private String category;

    /** 变更标题（必填） */
    private String title;

    /** 变更字段名（可空） */
    private String fieldName;

    /** 原值（可空） */
    private String oldValue;

    /** 新值（可空） */
    private String newValue;

    /** 变更原因（必填） */
    private String reason;

    /** 影响程度（必填）：low/medium/high */
    private String impact;

    /** 提交人（必填，审批人不得与之相同） */
    private String submitter;
}
