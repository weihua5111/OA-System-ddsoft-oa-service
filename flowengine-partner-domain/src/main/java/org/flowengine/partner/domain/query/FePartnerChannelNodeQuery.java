package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 渠道结构节点列表查询条件（契约 03 卷通用资源 channelTree / 附录 A.33，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId；
 * 分页只分根节点，子孙由应用层组装。
 */
@Data
@Accessors(chain = true)
public class FePartnerChannelNodeQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 关键字：节点名 / 区域 模糊 */
    private String keyword;

    /** 层级精确（自由文本，如 大区 / 省区 / 经销商） */
    private String level;

    /** 排序字段（白名单：name/amount/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}