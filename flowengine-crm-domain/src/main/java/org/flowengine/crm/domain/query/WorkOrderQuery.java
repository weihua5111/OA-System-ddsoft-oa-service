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
 * <p>ownerId 映射到 handler_id（工单的处理人即负责人）：工单表没有 owner_id 列，
 * 但对外的通用查询外壳（前端 CrmBaseQuery）固定带 ownerId，
 * 这里保留该字段并映射到处理人，避免上层为了对齐字段名而各写一套。
 */
@Data
@Accessors(chain = true)
public class WorkOrderQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键字：匹配工单标题 / 编号 */
    private String keyword;

    /** 负责人（映射 handler_id）；与 handlerId 同时传时以本字段为准 */
    private Long ownerId;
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
