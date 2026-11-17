package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 线索列表查询条件（契约 05 卷 §5.2 opportunity 族 / 附录 A.100.9，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 */
@Data
@Accessors(chain = true)
public class FePartnerLeadQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 关键字：公司名称 / 线索编号 / 联系人模糊（OR） */
    private String keyword;

    /** 状态精确：new / following / converted / invalid */
    private String status;

    /** 来源精确：伙伴报备 / 市场活动 / 官网注册 / 转介绍 */
    private String source;

    /** 区域精确 */
    private String region;

    /** 意向产品线精确 */
    private String intentLine;

    /** 排序字段（白名单：leadNo/company/contact/status/source/region/intentLine/createdAt/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}