package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 工单快照列表查询条件（契约 05 卷 §5.1 桥接 ticket / 附录 A.29，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 */
@Data
@Accessors(chain = true)
public class FePartnerTicketQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 优先级精确：high / medium / low */
    private String priority;

    /** 状态精确：open / assigned / resolved */
    private String status;

    /** 关键字：标题模糊 */
    private String keyword;

    /** 排序字段（白名单：partner/type/title/priority/status/assignee/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}