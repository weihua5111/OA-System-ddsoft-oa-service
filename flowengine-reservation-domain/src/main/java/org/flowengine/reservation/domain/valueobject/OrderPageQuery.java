package org.flowengine.reservation.domain.valueobject;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 预约单查询条件。
 * 20261007-chenweihua：台账页的筛选项有八个（形态/状态/单号/申请人/部门/日期区间/数据权限），
 * 逐个作为方法参数传会让仓储方法签名膨胀到无法阅读，且每加一个筛选项都要改所有调用点。
 * 收成一个查询对象后，新增筛选条件只改本类与仓储实现。
 *
 * <p>dataScope 是必传项而不是可选：漏传默认全量会造成越权，
 * 让调用方显式传入（哪怕是 ALL）能在 review 时一眼看出「这里考虑了数据权限没有」。
 */
@Getter
@Builder(toBuilder = true)
public final class OrderPageQuery {

    private final String bizForm;
    private final String status;
    private final String orderNo;
    private final String applicantName;

    /**
     * 申请人手机号。
     * 20261007-chenweihua：外部人员（免登）只能以手机号定位自己的单——
     * 他们没有 userId，手机号就是他在本系统里的唯一身份。
     * 放进查询对象而不是新开一个仓储方法，是为了让「外部人员查自己的单」与
     * 「内部人员查台账」共用同一套分页与过滤实现，避免两套 SQL 的口径漂移。
     */
    private final String applicantPhone;

    private final Long deptId;
    private final LocalDateTime dateFrom;
    private final LocalDateTime dateTo;
    private final Long serviceId;

    /** 数据权限过滤，必传 */
    private final DataScopeFilter dataScope;

    /** 工作台待办 Tab：pending_accept / pending_dispatch / sla_warn，普通查询为 null */
    private final String workbenchTab;

    /** 仅看我相关的单（受约人 / 申请人视角） */
    private final Long relatedUserId;
}
