package org.flowengine.application.cqrs.query;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.cqrs.query.IQueryHandler;
import org.flowengine.domain.cqrs.query.dept.DeptQuery;
import org.flowengine.domain.cqrs.query.dept.DeptQueryResult;
import org.flowengine.domain.readmodel.dept.DeptReadModel;
import org.flowengine.domain.readmodel.dept.DeptReadModelRepository;
import org.flowengine.domain.readmodel.dept.DeptQueryCondition;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 部门查询处理器
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务105
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeptQueryHandler implements IQueryHandler<DeptQuery, DeptQueryResult> {

    private final DeptReadModelRepository deptReadModelRepository;

    @Override
    public DeptQueryResult handle(DeptQuery query) {
        if (log.isDebugEnabled()) {
            log.debug("处理部门查询请求: deptId={}, parentId={}, tenantId={}",
                    query.getDeptId(), query.getParentId(), query.getTenantId());
        }

        // 单条查询
        if (query.getDeptId() != null) {
            return deptReadModelRepository.findById(query.getDeptId())
                    .map(DeptQueryResult::of)
                    .orElse(DeptQueryResult.of((DeptReadModel) null));
        }

        // 部门树查询
        if (query.getParentId() != null && query.getParentId() == 0L) {
            List<DeptReadModel> tree = deptReadModelRepository.findFullTree(query.getTenantId());
            return DeptQueryResult.of(tree);
        }

        // 叶子节点查询
        if (Boolean.TRUE.equals(query.getLeafOnly())) {
            List<DeptReadModel> leafs = deptReadModelRepository.findLeafDepts(query.getTenantId());
            return DeptQueryResult.of(leafs);
        }

        // 条件查询
        DeptQueryCondition cond = toCondition(query);

        if (query.getPageNum() > 0 && query.getPageSize() > 0) {
            List<DeptReadModel> records = deptReadModelRepository.findPage(cond, query.getPageNum(), query.getPageSize());
            long total = deptReadModelRepository.count(cond);
            return DeptQueryResult.ofPage(records, total, query.getPageNum(), query.getPageSize());
        }

        List<DeptReadModel> depts = deptReadModelRepository.findList(cond);
        return DeptQueryResult.of(depts);
    }

    @Override
    public Class<DeptQuery> getQueryType() {
        return DeptQuery.class;
    }

    private DeptQueryCondition toCondition(DeptQuery query) {
        DeptQueryCondition cond = new DeptQueryCondition();
        if (query.getParentId() != null) {
            cond.setParentId(query.getParentId());
        }
        if (query.getDeptName() != null && !query.getDeptName().isEmpty()) {
            cond.setDeptName(query.getDeptName());
        }
        if (query.getStatus() != null && !query.getStatus().isEmpty()) {
            cond.setStatus(query.getStatus());
        }
        if (query.getTenantId() != null) {
            cond.setTenantId(query.getTenantId());
        }
        if (query.getOrderBy() != null && !query.getOrderBy().isEmpty()) {
            cond.setOrderBy(query.getOrderBy());
        }
        if (query.getSortDirection() != null && !query.getSortDirection().isEmpty()) {
            cond.setSortDirection(query.getSortDirection());
        }
        return cond;
    }
}