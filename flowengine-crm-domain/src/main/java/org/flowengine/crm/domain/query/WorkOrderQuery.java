package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * CRM 工单列表查询条件。
 * 20261026-chenweihua：查询条件放在领域层而不是 application 层，
 * 因为 infrastructure 的仓储实现要按同一份条件拼 LambdaQueryWrapper，
 * 放 application 就得让基础设施反向依赖应用层，依赖方向倒转。
 *
 * <p><b>口径字段的设计（20261106-chenweihua 修正）</b>：原型《10. 工单管理》的分类页签是
 * 「全部工单 / 我发起的 / 我处理的 / 抄送给我的」，所以工单的归属<b>不是一个列</b>：
 * creator_id 是发起人、handler_id 是处理人，且 handler_id 允许为空（未分配）。
 * 此前只有一个 ownerId，且注释与实现各说一套（注释映射处理人、实现落到 handler_id 后又与
 * handlerId 互相覆盖），后果是「我发起的工单」在列表里根本筛不出来，
 * 而未分配处理人的工单一旦被收敛到 handler_id 就直接消失。
 * 现在拆成三个各管一件事的字段：
 * <ul>
 *   <li>{@code visibleToId} —— 数据范围口径写入这里，仓储映射成 (creator_id = ? OR handler_id = ?)，
 *       即「我发起的 或 我处理的」都算我的；</li>
 *   <li>{@code creatorId} / {@code handlerId} —— 前端页签的显式筛选，各自精确命中一列，
 *       与 visibleToId 之间是「显式条件优先」的关系（见 CrmDataScopeResolver 规则一）。</li>
 * </ul>
 */
@Data
@Accessors(chain = true)
public class WorkOrderQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键字：匹配工单标题 / 编号 */
    private String keyword;

    /** 数据范围口径写入这里：我发起的 或 我处理的 */
    private Long visibleToId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    private Long deptId;

    /** 记录创建时间区间 */
    private LocalDate dateStart;

    private LocalDate dateEnd;

    /** pending / returned / finished */
    private String status;

    /** normal / after_sale / repair */
    private String orderType;

    /** low / normal / high / urgent */
    private String priority;

    /** 处理人 */
    private Long handlerId;

    /** 创建人 */
    private Long creatorId;

    /** 关联客户 */
    private Long customerId;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;
}
