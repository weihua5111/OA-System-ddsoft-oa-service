package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 授信台账列表查询条件（契约 03 卷通用资源 credit / 附录 A.35，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 */
@Data
@Accessors(chain = true)
public class FePartnerCreditQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 关键字：经销商名模糊 */
    private String keyword;

    /** 授信状态精确：normal / warning / blocked */
    private String status;

    /** 伙伴 id（可选过滤，occupied 统计用） */
    private Long partnerId;

    /** 排序字段（白名单：dealer/creditLimit/used/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}