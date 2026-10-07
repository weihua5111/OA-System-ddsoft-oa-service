package org.flowengine.reservation.domain.valueobject;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * 订单聚合行（统计/BI 专用只读视图）。
 * 20261007-chenweihua：P5。统计与 BI 需要按日期×部门×服务聚合订单量，
 * 但不关心订单其余字段——为聚合单开一条只读查询，避免把 A3 的订单仓储端口
 * 拖进统计逻辑造成耦合。一行 = 一个 (日期, 部门, 服务) 分组的三个基础计数，
 * 派生指标（cancel_rate 等）由应用层计算，不进 SQL（可读、可测）。
 */
@Data
@Accessors(chain = true)
public class OrderStatAggRow implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private LocalDate statDate;
    private Long deptId;
    private Long serviceId;

    /** 总预约/报名单数（未取消） */
    private Long bookCount;

    /** 已完成数 */
    private Long doneCount;

    /** 已取消数 */
    private Long cancelCount;

    /**
     * 爽约数（noshow_flag='1'）。
     *
     * <p>部门统计要展示noshow，且完成率的分母含爽约——原先这个字段不存在，
     * noshow 在导出里恒为 0，而分母又把它算进去，完成率被系统性低估。
     */
    private Long noshowCount;
}
