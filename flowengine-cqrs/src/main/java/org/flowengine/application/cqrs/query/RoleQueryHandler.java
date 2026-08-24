package org.flowengine.application.cqrs.query;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.cqrs.query.IQueryHandler;
import org.flowengine.domain.cqrs.query.role.RoleQuery;
import org.flowengine.domain.cqrs.query.role.RoleQueryResult;
import org.flowengine.domain.readmodel.role.RoleReadModel;
import org.flowengine.domain.readmodel.role.RoleReadModelRepository;
import org.flowengine.domain.readmodel.role.RoleQueryCondition;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 角色查询处理器
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务105
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RoleQueryHandler implements IQueryHandler<RoleQuery, RoleQueryResult> {

    private final RoleReadModelRepository roleReadModelRepository;

    @Override
    public RoleQueryResult handle(RoleQuery query) {
        if (log.isDebugEnabled()) {
            log.debug("处理角色查询请求: roleId={}, roleKey={}, tenantId={}",
                    query.getRoleId(), query.getRoleKey(), query.getTenantId());
        }

        // 单条查询
        if (query.getRoleId() != null) {
            return roleReadModelRepository.findById(query.getRoleId())
                    .map(RoleQueryResult::of)
                    .orElse(RoleQueryResult.of((RoleReadModel) null));
        }

        // 条件查询
        RoleQueryCondition cond = toCondition(query);

        if (query.getPageNum() > 0 && query.getPageSize() > 0) {
            List<RoleReadModel> records = roleReadModelRepository.findPage(cond, query.getPageNum(), query.getPageSize());
            long total = roleReadModelRepository.count(cond);
            return RoleQueryResult.ofPage(records, total, query.getPageNum(), query.getPageSize());
        }

        List<RoleReadModel> roles = roleReadModelRepository.findList(cond);
        return RoleQueryResult.of(roles);
    }

    @Override
    public Class<RoleQuery> getQueryType() {
        return RoleQuery.class;
    }

    private RoleQueryCondition toCondition(RoleQuery query) {
        RoleQueryCondition cond = new RoleQueryCondition();
        if (query.getRoleName() != null && !query.getRoleName().isEmpty()) {
            cond.setRoleName(query.getRoleName());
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