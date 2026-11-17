package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 持续监控告警列表查询条件（契约 05 卷 §5.7 audit 族读面补充 / 附录 A.100.16）。
 * 20261116-chenweihua：按伙伴 / 状态 / 级别 / 来源过滤。
 */
@Data
@Accessors(chain = true)
public class FePartnerMonitorAlertQuery {

    /** 伙伴主档 id 精确 */
    private Long partnerId;

    /** 状态精确：open/acknowledged/resolved */
    private String status;

    /** 级别精确：high/medium/low */
    private String level;

    /** 来源精确：kyb/financial/quality/delivery/compliance */
    private String source;

    /** 排序字段（白名单：triggeredAt/status/level/source/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}