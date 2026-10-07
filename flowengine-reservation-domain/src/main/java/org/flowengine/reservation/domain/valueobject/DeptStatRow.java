package org.flowengine.reservation.domain.valueobject;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 部门统计聚合行（只读视图）。
 * 20261007-chenweihua：P3-21 的部门统计需要一个「按部门分组」的只读投影，
 * 但它与 {@link OrderStatAggRow}（P5 的 日期×部门×服务 聚合）口径不同——
 * 后者服务于 BI 快照的按日预聚合，本行服务于运营按部门看台账。
 *
 * <p>为什么不复用 P5 那个：P5 的口径把「已取消」也算进总数（它要算取消率），
 * 而运营看部门台账时「预约量」默认指有效单，把取消单算进去会让部门被质疑虚报。
 * 两个口径都要存在，所以两个投影也要分开，各自能被单测钉住。
 *
 * <p>行数 = 部门数，量级很小，故不建快照表，实时聚合即可。
 */
@Data
@Accessors(chain = true)
public class DeptStatRow implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long deptId;

    /** 部门名，部门已被删除时为 null，由应用层回落成「未知部门」 */
    private String deptName;

    /** 有效预约量：不含已取消/已驳回/已过期 */
    private Long total;

    /** 已完成数 */
    private Long completed;

    /** 已取消数（含驳回与过期，运营视角下都是「没约成」） */
    private Long cancelled;

    /** 爽约数 */
    private Long noshow;

    /** 平均评分，无评价时为 null */
    private Double avgScore;
}
