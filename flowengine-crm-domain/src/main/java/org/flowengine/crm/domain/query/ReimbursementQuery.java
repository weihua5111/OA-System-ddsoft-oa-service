package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 报销单查询条件。
 * 20261026-chenweihua：放 domain 层是因为基础设施层的仓储实现与应用层都要用它。
 *
 * <p>dateStart/dateEnd 落在 apply_time（timestamp）上时按「当天 00:00 到次日 00:00」比较，
 * 否则 dateEnd 当天的单据会被边界漏掉。
 */
@Data
@Accessors(chain = true)
public class ReimbursementQuery {

    /** 关键字：匹配报销单号、申请人姓名 */
    private String keyword;

    /** 负责人 id（报销单无 owner 语义，此字段仅为统一查询外壳而保留） */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 部门 id */
    private Long deptId;

    /** 申请人 id */
    private Long applicantId;

    /** 审批状态 */
    private String status;

    /** 申请时间起（含当天） */
    private LocalDate dateStart;

    /** 申请时间止（含当天） */
    private LocalDate dateEnd;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;
}
