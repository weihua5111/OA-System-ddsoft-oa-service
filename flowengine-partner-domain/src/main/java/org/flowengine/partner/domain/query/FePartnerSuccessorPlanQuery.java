package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 承接方案列表查询条件（契约 05 卷 §5.8 exit 族读面补充 / 附录 A.100.17）。
 * 20261116-chenweihua：exit 三表无 owner_id/dept_id 列，不做 owner 三档收敛（契约 §5.8 未定义读面）。
 */
@Data
@Accessors(chain = true)
public class FePartnerSuccessorPlanQuery {

    /** 所属退出案件 id 精确 */
    private Long exitId;

    /** 退出方伙伴主档 id 精确 */
    private Long partnerId;

    /** 承接方伙伴主档 id 精确 */
    private Long successorId;

    /** 状态精确：proposed/confirmed/active */
    private String status;

    /** 承接分类精确：region/product/customer/service */
    private String category;

    /** 排序字段（白名单：share/status/category/createdAt/confirmedAt/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}