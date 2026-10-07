package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.DeptStatVO;
import org.flowengine.reservation.application.support.ReservationDataScopeResolver;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.valueobject.DataScopeFilter;
import org.flowengine.reservation.domain.valueobject.DeptStatRow;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 部门统计应用服务（P3-21）。
 * 20261007-chenweihua：部门台账与导出。
 *
 * <p><b>为什么实时聚合而不是读快照</b>：部门台账的日期区间由运营任选（可能就查今天），
 * 而快照是 T+1 或按小时产出的——运营查「今天各部门约了多少」，快照里根本没有今天的数据。
 * 聚合本身走的是 (slot_date, applicant_dept_id) 上的索引，部门数×日期区间的量级完全撑得住。
 * BI 大屏才需要快照，因为它 15 秒轮询一次，不能直查订单表。
 *
 * <p><b>为什么统计不看服务的九项开关</b>：统计口径要的是「实际发生了多少单」，
 * 与流程怎么走无关。把开关带进统计会让「同一批数据在两种配置下算出两个数」，
 * 运营对不上账却找不到原因。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderStatApplicationService {

    /** 区间上限：超过一个季度多半是误操作，且聚合会明显变慢 */
    private static final int MAX_RANGE_DAYS = 92;

    private final FeRsvOrderRepository orderRepository;
    private final ReservationDataScopeResolver dataScopeResolver;

    /**
     * 部门统计。
     *
     * @param dateFrom 起始日期，可空（默认近 30 天）
     * @param dateTo   结束日期，可空（默认今天）
     * @param bizForm  业务形态，可空
     * @param deptId   指定部门，可空
     * @return 部门统计行
     */
    public List<DeptStatVO> deptStat(LocalDate dateFrom, LocalDate dateTo, String bizForm,
                                     Long deptId) {
        LocalDate to = dateTo == null ? LocalDate.now() : dateTo;
        LocalDate from = dateFrom == null ? to.minusDays(29) : dateFrom;
        if (from.isAfter(to)) {
            throw new ServiceException("开始日期不能晚于结束日期");
        }
        if (from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw new ServiceException("查询区间不能超过 " + MAX_RANGE_DAYS + " 天，请缩小范围后重试");
        }
        List<Long> visibleDepts = resolveVisibleDepts(deptId);
        List<DeptStatRow> rows = orderRepository.aggregateDeptStat(from, to, bizForm, visibleDepts);
        List<DeptStatVO> result = new ArrayList<>(rows.size());
        for (DeptStatRow row : rows) {
            result.add(toVO(row));
        }
        return result;
    }

    /**
     * 统计可见部门集合。
     * 20261007-chenweihua：ALL 模式返回 null 表示不限；DEPT/SERVICE 模式返回具体部门集合。
     * 显式指定 deptId 时取交集——不能因为调用方传了一个部门就绕过数据权限，
     * 否则「查指定部门」会变成越权读任意部门的入口。
     *
     * @param deptId 调用方指定的部门，可空
     * @return 可见部门集合，null 表示不限
     */
    private List<Long> resolveVisibleDepts(Long deptId) {
        DataScopeFilter filter = dataScopeResolver.resolveForAdminList();
        if (filter.isAll()) {
            return deptId == null ? null : List.of(deptId);
        }
        List<Long> allowed = filter.getDeptIds() == null ? List.of() : filter.getDeptIds();
        if (deptId == null) {
            return allowed;
        }
        return allowed.contains(deptId) ? List.of(deptId) : List.of();
    }

    private DeptStatVO toVO(DeptStatRow row) {
        DeptStatVO vo = new DeptStatVO();
        vo.setDeptId(row.getDeptId() == null ? null : String.valueOf(row.getDeptId()));
        // 部门被删除后聚合结果里 dept_name 为空，回落成「未知部门」而不是留空——
        // 留空会让报表上出现一行没有名字的数据，运营无法判断是脏数据还是前端渲染问题
        vo.setDeptName(StringUtils.isBlank(row.getDeptName())
            ? "未知部门" + (row.getDeptId() == null ? "" : "（" + row.getDeptId() + "）")
            : row.getDeptName());
        vo.setTotal(row.getTotal());
        vo.setCompleted(row.getCompleted());
        vo.setCancelled(row.getCancelled());
        vo.setNoshow(row.getNoshow());
        vo.setAvgScore(row.getAvgScore());
        long total = row.getTotal() == null ? 0L : row.getTotal();
        long completed = row.getCompleted() == null ? 0L : row.getCompleted();
        // 完成率在总量为 0 时给 null 而不是 0：0% 会被解读成「一单没完成」，
        // 而实际是「这个区间一单都没有」，两者对部门的含义完全不同
        vo.setCompleteRate(total == 0L ? null
            : Math.round((double) completed / total * 10000d) / 10000d);
        return vo;
    }
}
