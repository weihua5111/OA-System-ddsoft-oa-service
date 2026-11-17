package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 终端门店列表查询条件（契约 03 卷 §3.3 store/list，父伙伴 owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（门店表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerTerminalStoreQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 关键字：门店编号 / 门店名 / 城市 模糊 */
    private String keyword;

    /** 门店类型精确：flagship / specialty / hardware / convenience */
    private String type;

    /** 门店状态精确：active / closed / renovating */
    private String status;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：storeNo/name/coveredSkus/targetSkus/openedAt/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 desc */
    private String orderDirection;
}