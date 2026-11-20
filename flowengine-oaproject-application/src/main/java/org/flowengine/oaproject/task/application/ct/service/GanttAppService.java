package org.flowengine.oaproject.task.application.ct.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.application.ct.dto.GanttViewVO;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskDependency;
import org.flowengine.oaproject.task.domain.ct.repository.TaskDependencyRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskQuery;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.flowengine.oaproject.task.domain.ct.repository.UserNameGateway;
import org.flowengine.oaproject.task.domain.ct.scheduling.CpmCalculator;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 20261116-chenweihua：甘特视图应用服务（ct 重构 T0-06）
 *
 * <p>服务端计算 CPM 并真实下发浮动时间/关键路径；依赖批量查询（防 N+1）；
 * 姓名服务端解析；数据范围强制；分页上限 200（更大规模 M1 按时间窗加载）。
 */
@Service
@RequiredArgsConstructor
public class GanttAppService {

    private final TaskRepository taskRepository;
    private final TaskDependencyRepository dependencyRepository;
    private final UserNameGateway userNameGateway;
    private final CtDataScopeResolver scopeResolver;

    public GanttViewVO gantt(Long setId) {
        TaskQuery query = new TaskQuery();
        query.setSetId(setId);
        query.setPageSize(TaskQuery.MAX_PAGE_SIZE);
        query.setOrderBy("plan_start");
        query.setOrderAsc(true);
        List<Task> tasks = taskRepository.page(query, scopeResolver.resolveCurrent()).rows();
        if (tasks.isEmpty()) {
            return new GanttViewVO(List.of(), List.of());
        }
        List<Long> ids = tasks.stream().map(Task::getId).toList();
        List<TaskDependency> deps = dependencyRepository.findByTaskIds(ids);

        List<CpmCalculator.Node> nodes = tasks.stream()
                .map(t -> new CpmCalculator.Node(t.getId(), durationDays(t)))
                .toList();
        // ct_dependency(task_id=A 依赖 target=B) → CPM 边 前置B → 后继A
        List<CpmCalculator.Edge> edges = deps.stream()
                .map(d -> new CpmCalculator.Edge(d.getTargetTaskId(), d.getTaskId(),
                        d.getDepType(), d.getLagDays() == null ? 0 : d.getLagDays()))
                .toList();
        Map<Long, CpmCalculator.Result> cpm = CpmCalculator.compute(nodes, edges).stream()
                .collect(Collectors.toMap(CpmCalculator.Result::taskId, Function.identity()));

        List<Long> ownerIds = tasks.stream().map(Task::getOwnerId).filter(java.util.Objects::nonNull).toList();
        Map<Long, String> names = userNameGateway.namesOf(ownerIds);

        List<GanttViewVO.GanttTaskVO> rows = new ArrayList<>();
        for (Task t : tasks) {
            CpmCalculator.Result r = cpm.get(t.getId());
            rows.add(new GanttViewVO.GanttTaskVO(
                    t.getId(), t.getTaskNo(), t.getTitle(), t.getStatusCode(), t.getPriority(),
                    t.getOwnerId(), names.get(t.getOwnerId()), t.getParentId(),
                    t.getPlanStart(), t.getPlanEnd(), t.getActualStart(), t.getActualEnd(), t.getDueDate(),
                    t.getProgress(), t.getEstHours(), t.getActualHours(),
                    t.isBlocked(), t.getBlockReason(), durationDays(t),
                    r == null ? 0 : r.totalFloat(), r == null ? 0 : r.freeFloat(),
                    r != null && r.critical()));
        }
        List<GanttViewVO.DependencyVO> depRows = deps.stream()
                .map(d -> new GanttViewVO.DependencyVO(d.getTaskId(), d.getTargetTaskId(), d.getDepType(), d.getLagDays()))
                .toList();
        return new GanttViewVO(rows, depRows);
    }

    /** 工期天数：排期跨度（含首尾）优先，其次预估工时/8h，兜底 1 天 */
    private int durationDays(Task t) {
        if (t.getPlanStart() != null && t.getPlanEnd() != null) {
            long days = ChronoUnit.DAYS.between(t.getPlanStart().toLocalDate(), t.getPlanEnd().toLocalDate()) + 1;
            return (int) Math.max(1, days);
        }
        if (t.getEstHours() != null && t.getEstHours().compareTo(BigDecimal.ZERO) > 0) {
            return Math.max(1, t.getEstHours().divide(BigDecimal.valueOf(8), 0, RoundingMode.CEILING).intValue());
        }
        return 1;
    }
}