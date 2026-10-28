package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 审批单列表查询条件。
 * 20261026-chenweihua：筛选位放在 domain 层，infrastructure 与 application 都要用；
 * 放在 application 层会让基础设施层反向依赖应用层。
 *
 * <p><b>ownerId 不参与过滤</b>：审批单没有「负责人」概念，归属人语义由
 * applicantId（申请人）与 currentApproverId（当前审批人）承担。
 * 该字段保留只是为了全模块查询形状一致，避免各实体查询条件接口不统一。
 */
@Data
@Accessors(chain = true)
public class ApprovalQuery {

    /** 关键字：匹配审批单号 / 业务单据名称 */
    private String keyword;

    /** 保留字段：审批单无负责人语义，不参与过滤（见类注释） */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 申请部门 */
    private Long deptId;

    /** 申请时间起（含） */
    private LocalDate dateStart;

    /** 申请时间止（含） */
    private LocalDate dateEnd;

    /** 业务类型 */
    private String bizType;

    /**
     * 业务单据 id。
     * 20261026-chenweihua：订单提交审批时要反查「这张单对应的待审批审批单」，
     * 没有这个筛选位就只能把审批中的单子全捞出来在内存里比对，数据量一大就拖垮提交动作。
     */
    private Long bizId;

    /** 审批状态 */
    private String status;

    /** 申请人 */
    private Long applicantId;

    /** 当前审批人 */
    private Long currentApproverId;
}
