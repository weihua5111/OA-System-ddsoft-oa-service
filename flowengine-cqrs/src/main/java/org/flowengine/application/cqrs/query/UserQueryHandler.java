package org.flowengine.application.cqrs.query;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.cqrs.query.IQueryHandler;
import org.flowengine.domain.cqrs.query.user.UserQuery;
import org.flowengine.domain.cqrs.query.user.UserQueryResult;
import org.flowengine.domain.readmodel.user.UserReadModel;
import org.flowengine.domain.readmodel.user.UserReadModelRepository;
import org.flowengine.domain.readmodel.user.UserQueryCondition;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 用户查询处理器
 * <p>
 * 职责：处理所有用户读操作，返回 UserReadModel。
 * 严格遵循 CQRS 原则，不处理任何写操作。
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务105
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserQueryHandler implements IQueryHandler<UserQuery, UserQueryResult> {

    private final UserReadModelRepository userReadModelRepository;

    @Override
    public UserQueryResult handle(UserQuery query) {
        if (log.isDebugEnabled()) {
            log.debug("处理用户查询请求: userId={}, userName={}, deptId={}, page={}",
                    query.getUserId(), query.getUserName(), query.getDeptId(), query.getPageNum());
        }

        // ==================== 单条查询 ====================
        if (query.getUserId() != null) {
            return userReadModelRepository.findById(query.getUserId())
                    .map(UserQueryResult::of)
                    .orElse(UserQueryResult.of((UserReadModel) null));
        }

        if (query.getUserName() != null && !query.getUserName().isEmpty()) {
            return userReadModelRepository.findByUserName(query.getUserName())
                    .map(UserQueryResult::of)
                    .orElse(UserQueryResult.of((UserReadModel) null));
        }

        // ==================== 条件查询 ====================
        UserQueryCondition condition = toCondition(query);

        // 分页查询
        if (query.getPageNum() > 0 && query.getPageSize() > 0) {
            List<UserReadModel> records = userReadModelRepository.findPage(condition, query.getPageNum(), query.getPageSize());
            long total = userReadModelRepository.count(condition);
            return UserQueryResult.ofPage(records, total, query.getPageNum(), query.getPageSize());
        }

        // 列表查询
        List<UserReadModel> users = userReadModelRepository.findList(condition);
        return UserQueryResult.of(users);
    }

    @Override
    public Class<UserQuery> getQueryType() {
        return UserQuery.class;
    }

    // ==================== 辅助方法 ====================

    private UserQueryCondition toCondition(UserQuery query) {
        UserQueryCondition cond = new UserQueryCondition();

        if (query.getDeptId() != null) {
            cond.setDeptId(query.getDeptId());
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
