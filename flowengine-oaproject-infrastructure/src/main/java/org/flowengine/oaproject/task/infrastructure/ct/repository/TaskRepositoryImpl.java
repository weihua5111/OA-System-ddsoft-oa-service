package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.ProgressMode;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.repository.DataScope;
import org.flowengine.oaproject.task.domain.ct.repository.TaskQuery;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtTaskPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtTaskMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 20261116-chenweihua：任务仓储实现（ct 重构 T0-02/T0-05）
 *
 * <p>要点：雪花 ID（ASSIGN_ID）；@Version 乐观锁（宿主拦截器已注册），
 * 更新返回 0 即冲突；数据范围走 ct_member EXISTS 半连接（可索引）；
 * 分页强制上限 200；统计走 SQL count，禁内存全量聚合。
 */
@Repository("oaprojectCtTaskRepositoryImpl")
@RequiredArgsConstructor
public class TaskRepositoryImpl implements TaskRepository {

    private static final Set<String> TERMINAL_CODES = Set.of("DONE", "CANCELLED", "VOID");
    private static final Set<String> DOING_CODES = Set.of("DOING", "SUBMITTED", "AUDITING", "PAUSED");
    private static final Set<String> ORDER_WHITELIST =
            Set.of("create_time", "update_time", "due_date", "priority", "plan_start", "sort_order");

    private final CtTaskMapper mapper;

    @Override
    public Long save(Task task) {
        CtTaskPO po = toPO(task);
        if (task.getId() == null) {
            mapper.insert(po);
            task.setId(po.getId());
            return po.getId();
        }
        po.setUpdateTime(LocalDateTime.now());
        int rows = mapper.updateById(po);
        if (rows == 0) {
            throw new OptimisticConflictException(task.getId());
        }
        task.setVersion(task.getVersion() == null ? 1L : task.getVersion() + 1);
        return po.getId();
    }

    @Override
    public Task findById(Long id) {
        return toDomain(mapper.selectById(id));
    }

    @Override
    public Task findByTaskNo(String taskNo) {
        LambdaQueryWrapper<CtTaskPO> w = new LambdaQueryWrapper<>();
        w.eq(CtTaskPO::getTaskNo, taskNo);
        return toDomain(mapper.selectOne(w));
    }

    @Override
    public List<Task> findByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectByIds(ids).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Task> findChildren(Long parentId) {
        LambdaQueryWrapper<CtTaskPO> w = new LambdaQueryWrapper<>();
        w.eq(CtTaskPO::getParentId, parentId).orderByAsc(CtTaskPO::getSortOrder);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public PageResult page(TaskQuery query, DataScope scope) {
        LambdaQueryWrapper<CtTaskPO> w = buildWrapper(query, scope);
        applyOrder(w, query);
        Page<CtTaskPO> p = mapper.selectPage(
                new Page<>(query.normalizedPageNum(), query.normalizedPageSize()), w);
        List<Task> rows = p.getRecords().stream().map(this::toDomain).toList();
        return new PageResult(p.getTotal(), rows, query.normalizedPageNum(), query.normalizedPageSize());
    }

    @Override
    public TaskStats statistics(TaskQuery query, DataScope scope) {
        long total = mapper.selectCount(buildWrapper(query, scope));
        LambdaQueryWrapper<CtTaskPO> doneW = buildWrapper(query, scope);
        doneW.eq(CtTaskPO::getStatusCode, "DONE");
        long done = mapper.selectCount(doneW);
        LambdaQueryWrapper<CtTaskPO> doingW = buildWrapper(query, scope);
        doingW.in(CtTaskPO::getStatusCode, DOING_CODES);
        long inProgress = mapper.selectCount(doingW);
        LambdaQueryWrapper<CtTaskPO> overdueW = buildWrapper(query, scope);
        overdueOnly(overdueW);
        long overdue = mapper.selectCount(overdueW);
        return new TaskStats(total, done, inProgress, overdue);
    }

    @Override
    public int softDelete(Collection<Long> ids, Long operatorId) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<CtTaskPO> w = new LambdaUpdateWrapper<>();
        w.in(CtTaskPO::getId, ids)
                .eq(CtTaskPO::getDelFlag, 0)
                .set(CtTaskPO::getDelFlag, 1)
                .set(CtTaskPO::getDeleteBy, operatorId)
                .set(CtTaskPO::getDeleteTime, LocalDateTime.now());
        return mapper.update(null, w);
    }

    private LambdaQueryWrapper<CtTaskPO> buildWrapper(TaskQuery q, DataScope scope) {
        LambdaQueryWrapper<CtTaskPO> w = new LambdaQueryWrapper<>();
        if (q.getKeyword() != null && !q.getKeyword().isBlank()) {
            w.and(x -> x.like(CtTaskPO::getTitle, q.getKeyword())
                    .or().like(CtTaskPO::getTaskNo, q.getKeyword()));
        }
        if (q.getStatusCodes() != null && !q.getStatusCodes().isEmpty()) {
            w.in(CtTaskPO::getStatusCode, q.getStatusCodes());
        }
        if (q.getPriorities() != null && !q.getPriorities().isEmpty()) {
            w.in(CtTaskPO::getPriority, q.getPriorities());
        }
        if (q.getOwnerId() != null) {
            w.eq(CtTaskPO::getOwnerId, q.getOwnerId());
        }
        if (q.getCreatorId() != null) {
            w.eq(CtTaskPO::getCreatorId, q.getCreatorId());
        }
        if (q.getSetId() != null) {
            w.eq(CtTaskPO::getSetId, q.getSetId());
        }
        if (q.getProjectId() != null) {
            w.eq(CtTaskPO::getProjectId, q.getProjectId());
        }
        if (q.getParentId() != null) {
            w.eq(CtTaskPO::getParentId, q.getParentId());
        }
        if (Boolean.TRUE.equals(q.getRootOnly())) {
            w.isNull(CtTaskPO::getParentId);
        }
        if (q.getTypeCode() != null) {
            w.eq(CtTaskPO::getTypeCode, q.getTypeCode());
        }
        if (q.getDueFrom() != null) {
            w.ge(CtTaskPO::getDueDate, q.getDueFrom());
        }
        if (q.getDueTo() != null) {
            w.le(CtTaskPO::getDueDate, q.getDueTo());
        }
        if (q.getCreatedFrom() != null) {
            w.ge(CtTaskPO::getCreateTime, q.getCreatedFrom());
        }
        if (q.getCreatedTo() != null) {
            w.le(CtTaskPO::getCreateTime, q.getCreatedTo());
        }
        if (Boolean.TRUE.equals(q.getOverdueOnly())) {
            overdueOnly(w);
        }
        if (Boolean.TRUE.equals(q.getBlockedOnly())) {
            w.isNotNull(CtTaskPO::getBlockReason).ne(CtTaskPO::getBlockReason, "");
        }
        if (q.getTagIds() != null && !q.getTagIds().isEmpty()) {
            // 标签过滤走关系表半连接；{0} 为 MP 参数占位，逐值展开
            StringBuilder exists = new StringBuilder("select 1 from ct_tag_rel r where r.task_id = ct_task.id and r.tag_id in (");
            Object[] vals = q.getTagIds().toArray();
            for (int i = 0; i < vals.length; i++) {
                exists.append(i == 0 ? "{" + i + "}" : ",{" + i + "}");
            }
            exists.append(")");
            w.exists(exists.toString(), vals);
        }
        if (q.getInvolvedUserId() != null) {
            Long uid = q.getInvolvedUserId();
            w.and(x -> x.eq(CtTaskPO::getOwnerId, uid)
                    .or().exists("select 1 from ct_member m where m.task_id = ct_task.id and m.user_id = {0}", uid));
        }
        applyDataScope(w, scope);
        return w;
    }

    private void applyDataScope(LambdaQueryWrapper<CtTaskPO> w, DataScope scope) {
        if (scope == null || scope.all()) {
            return;
        }
        Long uid = scope.userId();
        List<Long> depts = scope.deptIds();
        w.and(x -> {
            x.eq(CtTaskPO::getOwnerId, uid)
                    .or().eq(CtTaskPO::getCreatorId, uid)
                    .or().exists("select 1 from ct_member m where m.task_id = ct_task.id and m.user_id = {0}", uid);
            if (depts != null && !depts.isEmpty()) {
                x.or().in(CtTaskPO::getDeptId, depts);
            }
        });
    }

    private void overdueOnly(LambdaQueryWrapper<CtTaskPO> w) {
        w.isNotNull(CtTaskPO::getDueDate)
                .lt(CtTaskPO::getDueDate, LocalDateTime.now())
                .notIn(CtTaskPO::getStatusCode, TERMINAL_CODES);
    }

    private void applyOrder(LambdaQueryWrapper<CtTaskPO> w, TaskQuery q) {
        String col = ORDER_WHITELIST.contains(q.getOrderBy()) ? q.getOrderBy() : "create_time";
        boolean asc = q.isOrderAsc();
        switch (col) {
            case "due_date" -> w.orderBy(true, asc, CtTaskPO::getDueDate);
            case "priority" -> w.orderBy(true, asc, CtTaskPO::getPriority);
            case "plan_start" -> w.orderBy(true, asc, CtTaskPO::getPlanStart);
            case "sort_order" -> w.orderBy(true, asc, CtTaskPO::getSortOrder);
            case "update_time" -> w.orderBy(true, asc, CtTaskPO::getUpdateTime);
            default -> w.orderBy(true, asc, CtTaskPO::getCreateTime);
        }
    }

    private Task toDomain(CtTaskPO po) {
        if (po == null) {
            return null;
        }
        Task t = new Task();
        BeanUtils.copyProperties(po, t);
        t.setCreateBy(po.getCreateBy() == null ? null : String.valueOf(po.getCreateBy()));
        t.setUpdateBy(po.getUpdateBy() == null ? null : String.valueOf(po.getUpdateBy()));
        t.setVersion(po.getVersion() == null ? 0L : po.getVersion().longValue());
        t.setDeleted(po.getDelFlag() != null && po.getDelFlag() == 1);
        t.setProgressMode(ProgressMode.of(po.getProgressMode()));
        return t;
    }

    private CtTaskPO toPO(Task t) {
        CtTaskPO po = new CtTaskPO();
        BeanUtils.copyProperties(t, po);
        po.setCreateBy(parseLong(t.getCreateBy()));
        po.setUpdateBy(parseLong(t.getUpdateBy()));
        po.setVersion(t.getVersion() == null ? 0 : t.getVersion().intValue());
        po.setProgressMode(t.getProgressMode() == null ? "MANUAL" : t.getProgressMode().name());
        // delFlag 交给 @TableLogic/DB 默认值，更新时不覆盖
        po.setDelFlag(null);
        return po;
    }

    private Long parseLong(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}