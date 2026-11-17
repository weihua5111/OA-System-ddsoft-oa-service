package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 评标专家列表查询（契约 06 卷 §6.5.1）。20261117-chenweihua：keyword 姓名/单位模糊；状态/专业过滤。
 */
@Data
@Accessors(chain = true)
public class FeTenderExpertQuery {
    private String keyword;
    private String status;
    private String major;
    private String sort;
    private String orderDirection;
}