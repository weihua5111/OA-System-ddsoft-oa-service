package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门店档案列表查询条件（契约 03 卷通用资源 store / 附录 A.47，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 * 注意与专项终端门店（channel/store）是两个资源。
 */
@Data
@Accessors(chain = true)
public class FePartnerStoreQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 关键字：经销商名 / 门店名 / 城市 模糊 */
    private String keyword;

    /** 营业状态精确：open / closed / renovating */
    private String status;

    /** 排序字段（白名单：dealer/name/city/area/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}