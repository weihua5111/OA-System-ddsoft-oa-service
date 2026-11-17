package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 提货配额列表查询条件（契约 04 卷专项 X2 / 附录 A.58，company 档）。
 * 20261116-chenweihua：公司档无归属收敛；四维过滤伙伴+区域+产品线+期间。
 */
@Data
@Accessors(chain = true)
public class FePartnerQuotaQuery {

    /** 关键字：配额编号模糊 */
    private String keyword;

    /** 伙伴 id 精确 */
    private Long partnerId;

    /** 提货区域精确 */
    private String region;

    /** 提货产品线精确 */
    private String line;

    /** 期间精确 yyyy-MM */
    private String period;

    /** 状态精确：active / frozen / expired / closed */
    private String status;

    /** 排序字段（白名单：quotaNo/partnerId/region/line/period/limitAmount/usedAmount/status/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}
