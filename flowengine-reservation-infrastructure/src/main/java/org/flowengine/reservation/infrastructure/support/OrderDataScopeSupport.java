package org.flowengine.reservation.infrastructure.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.enums.DataScopeEnum;
import org.flowengine.reservation.domain.valueobject.DataScopeFilter;
import org.flowengine.reservation.infrastructure.mapper.RsvDeptScopeMapper;
import org.flowengine.reservation.infrastructure.po.SysDeptScopePO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 订单数据权限过滤支持。
 * 20261007-chenweihua：P3-20 的三模式（ALL / DEPT / SERVICE）只在本类落地一次，
 * 所有订单查询统一调用 {@link #apply}，查询方法本身不写任何权限条件。
 *
 * <p><b>为什么不做成 MyBatis 拦截器</b>：拦截器全局生效，会连统计聚合、定时任务、
 * 导出这些<b>本就该看全量</b>的场景一起过滤掉，届时又得加一堆开关把它关掉，
 * 比显式调用更容易漏。显式调用的代价是每个查询多一行代码，
 * 收益是「谁能看到什么」在调用处一眼可见，review 时能逐条核对。
 *
 * <p>DEPT 模式的下级部门靠 sys_dept.ancestors 的 {@code 0,100,101} 前缀匹配。
 * 用它而不是递归查询，是因为部门层级虽然不深但部门数量可能很大，
 * 递归要逐层发 SQL，而 ancestors 一条 LIKE 就能拿到全部子孙。
 */
@Component
@RequiredArgsConstructor
public class OrderDataScopeSupport {

    private final RsvDeptScopeMapper deptMapper;

    /**
     * 把数据权限条件注入订单查询。
     *
     * @param wrapper 订单查询条件
     * @param filter  数据权限过滤，为空或 ALL 时不过滤
     */
    public void apply(LambdaQueryWrapper<FeRsvOrder> wrapper, DataScopeFilter filter) {
        if (filter == null || filter.isAll()) {
            return;
        }
        if (filter.getScope() == DataScopeEnum.DEPT) {
            List<Long> deptIds = filter.getDeptIds();
            if (deptIds == null || deptIds.isEmpty()) {
                // 一个部门都看不到时返回空结果而不是全量——
                // 空集合最常见于「该用户未归属任何部门」，此时放开全量等于越权
                wrapper.eq(FeRsvOrder::getApplicantDeptId, -1L);
                return;
            }
            wrapper.in(FeRsvOrder::getApplicantDeptId, deptIds);
            return;
        }
        // SERVICE 模式：申请人、受约人、派单人三者之一即可见
        List<Long> serviceIds = filter.getServiceIds();
        Long userId = filter.getUserId();
        wrapper.and(w -> {
            if (userId != null) {
                w.eq(FeRsvOrder::getApplicantUserId, userId)
                    .or().eq(FeRsvOrder::getAssigneeUserId, userId);
            }
            if (serviceIds != null && !serviceIds.isEmpty()) {
                w.or().in(FeRsvOrder::getServiceId, serviceIds);
            }
            // 三个条件都为空时给一个恒假条件，避免 and(...) 里空内容导致括号为空
            if (userId == null && (serviceIds == null || serviceIds.isEmpty())) {
                w.eq(FeRsvOrder::getId, -1L);
            }
        });
    }

    /**
     * 解析部门及其全部下级部门的 ID。
     *
     * @param deptId 部门主键，为空返回空列表
     * @return 本部门 + 全部下级的 ID
     */
    public List<Long> resolveDeptIds(Long deptId) {
        if (deptId == null) {
            return List.of();
        }
        LambdaQueryWrapper<SysDeptScopePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(SysDeptScopePO::getDeptId)
            .eq(SysDeptScopePO::getDelFlag, "0")
            // ancestors 形如 0,100,101，用前缀匹配即可覆盖全部子孙；
            // 同时用 eq(parent_id) 兜住 ancestors 为空的历史脏数据
            .and(w -> w.likeRight(SysDeptScopePO::getAncestors, "0," + deptId)
                .or().like(SysDeptScopePO::getAncestors, "," + deptId + ",")
                .or().eq(SysDeptScopePO::getParentId, deptId));
        List<SysDeptScopePO> rows = deptMapper.selectList(wrapper);
        List<Long> result = new ArrayList<>(rows.size() + 1);
        result.add(deptId);
        for (SysDeptScopePO row : rows) {
            if (row.getDeptId() != null && !deptId.equals(row.getDeptId())) {
                result.add(row.getDeptId());
            }
        }
        return result;
    }

    /**
     * 查部门名称。
     * 20261007-chenweihua：订单只存 applicant_dept_id，详情页要显示部门名。
     * 部门是系统主数据，预约域只读不写，故这里走同一个只读投影。
     *
     * @param deptId 部门主键，为空返回 null
     * @return 部门名，查不到返回 null
     */
    public String deptName(Long deptId) {
        if (deptId == null) {
            return null;
        }
        LambdaQueryWrapper<SysDeptScopePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(SysDeptScopePO::getDeptName)
            .eq(SysDeptScopePO::getDeptId, deptId)
            .eq(SysDeptScopePO::getDelFlag, "0")
            .last("LIMIT 1");
        SysDeptScopePO row = deptMapper.selectOne(wrapper);
        return row == null ? null : row.getDeptName();
    }

    /**
     * 非空判断，供仓储实现复用，避免各处各写一套判空。
     *
     * @param value 待判断字符串
     * @return true=有值
     */
    public boolean filled(String value) {
        return StringUtils.isNotBlank(value);
    }
}
