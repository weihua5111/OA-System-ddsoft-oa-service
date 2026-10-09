package org.flowengine.reservation.infrastructure.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.enums.DataScopeEnum;
import org.flowengine.reservation.domain.valueobject.DataScopeFilter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderPO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 订单数据权限过滤支持（基础设施层）。
 * 20261007-chenweihua：P3-20 的三模式（ALL / DEPT / SERVICE）只在本类落地一次，
 * 所有订单查询统一调用 {@link #apply}，查询方法本身不写任何权限条件。
 *
 * <p><b>为什么不做成 MyBatis 拦截器</b>：拦截器全局生效，会连统计聚合、定时任务、
 * 导出这些<b>本就该看全量</b>的场景一起过滤掉，届时又得加一堆开关把它关掉，
 * 比显式调用更容易漏。显式调用的代价是每个查询多一行代码，
 * 收益是「谁能看到什么」在调用处一眼可见，review 时能逐条核对。
 *
 * <p><b>20261009-audit</b>：本类原先还承担「查部门树 / 部门名」的职责，
 * 导致应用层为拿部门名而直接依赖 infrastructure，违反规范 §5.4（application 不得依赖 infrastructure）。
 * 那部分已拆到 {@code DeptScopeRepositoryImpl}（实现领域端口 {@code DeptScopeRepository}），
 * 本类只保留「把过滤条件下推到 SQL」的纯基础设施职责。
 */
@Component
@RequiredArgsConstructor
public class OrderDataScopeSupport {

    /**
     * 把数据权限条件注入订单查询。
     *
     * <p>DEPT 模式的下级部门靠 sys_dept.ancestors 的 {@code 0,100,101} 前缀匹配，
     * 由 {@code DeptScopeRepository#resolveDeptIds} 预先展开成 ID 列表后传入，
     * 本方法只负责把 ID 列表翻译成 IN 条件。
     *
     * @param wrapper 订单查询条件
     * @param filter  数据权限过滤，为空或 ALL 时不过滤
     */
    public void apply(LambdaQueryWrapper<FeRsvOrderPO> wrapper, DataScopeFilter filter) {
        if (filter == null || filter.isAll()) {
            return;
        }
        if (filter.getScope() == DataScopeEnum.DEPT) {
            List<Long> deptIds = filter.getDeptIds();
            if (deptIds == null || deptIds.isEmpty()) {
                // 一个部门都看不到时返回空结果而不是全量——
                // 空集合最常见于「该用户未归属任何部门」，此时放开全量等于越权
                wrapper.eq(FeRsvOrderPO::getApplicantDeptId, -1L);
                return;
            }
            wrapper.in(FeRsvOrderPO::getApplicantDeptId, deptIds);
            return;
        }
        // SERVICE 模式：申请人、受约人、派单人三者之一即可见
        List<Long> serviceIds = filter.getServiceIds();
        Long userId = filter.getUserId();
        wrapper.and(w -> {
            if (userId != null) {
                w.eq(FeRsvOrderPO::getApplicantUserId, userId)
                    .or().eq(FeRsvOrderPO::getAssigneeUserId, userId);
            }
            if (serviceIds != null && !serviceIds.isEmpty()) {
                w.or().in(FeRsvOrderPO::getServiceId, serviceIds);
            }
            // 三个条件都为空时给一个恒假条件，避免 and(...) 里空内容导致括号为空
            if (userId == null && (serviceIds == null || serviceIds.isEmpty())) {
                w.eq(FeRsvOrderPO::getId, -1L);
            }
        });
    }
}
