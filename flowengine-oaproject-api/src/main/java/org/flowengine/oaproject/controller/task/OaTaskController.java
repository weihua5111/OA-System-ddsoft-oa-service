package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.*;
import org.flowengine.oaproject.task.application.service.CollabTaskActionService;
import org.flowengine.oaproject.task.application.service.OaTaskCalendarService;
import org.flowengine.oaproject.task.application.service.OaTaskLoadService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * OA任务管理Controller
 * 提供任务的基础CRUD、多视图查询、状态操作等功能
 *
 */
@RestController
@RequestMapping("/oa/task")
@Validated
public class OaTaskController extends OaTaskBaseController {

    private static final Logger log = LoggerFactory.getLogger(OaTaskController.class);

    private final OaTaskService taskService;
    private final OaTaskCalendarService calendarService;
    private final OaTaskLoadService loadService;
    private final CollabTaskActionService actionService;

    public OaTaskController(OaTaskService taskService,
                            OaTaskCalendarService calendarService,
                            OaTaskLoadService loadService,
                            CollabTaskActionService actionService) {
        this.taskService = taskService;
        this.calendarService = calendarService;
        this.loadService = loadService;
        this.actionService = actionService;
    }

    // ==================== 任务基础CRUD ====================

    /**
     * 分页查询任务列表
     */
    @GetMapping("/page")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getTaskPage(@Valid OaTaskQueryDTO query) {
        long start = System.currentTimeMillis();
        IPage<OaTaskVO> page = taskService.queryTaskPage(query);
        log.info("[Performance] TaskPage query, page={}, cost={}ms", query.pageNo(), System.currentTimeMillis() - start);
        return R.ok(page);
    }

    /**
     * 查询任务详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getTaskDetail(@PathVariable Long id) {
        long start = System.currentTimeMillis();
        // 改调三参重载，查看详情同时写查看日志
        OaTaskVO vo = taskService.getTaskDetail(id, getCurrentUserId(), getCurrentUserName());
        log.info("[Performance] TaskDetail query, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(vo);
    }

    /**
     * 根据流水号查询任务
     */
    @GetMapping("/detail/no/{taskNo}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getTaskByTaskNo(@PathVariable String taskNo) {
        OaTaskVO vo = taskService.getTaskByTaskNo(taskNo);
        // 同 detail/{id}：经三参重载统一记录查看日志（先按编号取 id）
        vo = taskService.getTaskDetail(vo.id(), getCurrentUserId(), getCurrentUserName());
        return R.ok(vo);
    }

    /**
     * 查询直接子任务列表（任务分解 / 检查事项关联子任务下拉用）
     *
     * <p>：只返回 parent_id = taskId 的一层子任务，
     * 详情抽屉打开时按需拉取，不参与主列表分页，因此不加权限（与 detail 同级读权限）。
     */
    @GetMapping("/children/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getChildren(@PathVariable Long taskId) {
        return R.ok(taskService.getChildren(taskId));
    }

    /**
     * 创建任务
     */
    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:add")
    public R<?> createTask(@RequestBody @Valid OaTaskCreateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        String userName = getCurrentUserUserName();
        Map<String, Object> result = actionService.create(userId, userName, dto);
        Long id = ((Number) result.get("taskId")).longValue();
        log.info("[Performance] Task created, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新任务
     */
    @PutMapping("/update")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> updateTask(@RequestBody @Valid OaTaskUpdateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        String userName = getCurrentUserUserName();
        actionService.update(userId, userName, dto);
        log.info("[Performance] Task updated, id={}, cost={}ms", dto.id(), System.currentTimeMillis() - start);
        return R.ok();
    }

    /**
     * 删除任务
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:remove")
    public R<?> deleteTask(@PathVariable Long id) {
        taskService.deleteTask(id, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 批量删除任务
     */
    @DeleteMapping("/delete/batch")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:remove")
    public R<?> batchDeleteTasks(@RequestBody List<Long> ids) {
        taskService.batchDeleteTasks(ids, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    // ==================== 任务状态操作 ====================

    /**
     * 更新任务状态
     *
     * reason 可选：抽屉与监控台改状态时填写的原因此前被丢弃，
     * 传下来由 service 并入日志 action_desc 留痕
     */
    @PutMapping("/status/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> updateStatus(@PathVariable Long id, @RequestParam Integer status,
                             @RequestParam(required = false) String reason) {
        if (status != null && status == OaTaskStatus.COMPLETED) {
            actionService.complete(getCurrentUserId(), getCurrentUserUserName(), id);
            return R.ok();
        }
        taskService.updateTaskStatus(id, status, reason, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 更新任务进度
     */
    @PutMapping("/progress/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> updateProgress(@PathVariable Long id, @RequestParam Integer progress) {
        taskService.updateTaskProgress(id, progress, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 完成任务
     */
    @PutMapping("/finish/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:finish")
    public R<?> finishTask(@PathVariable Long id) {
        actionService.complete(getCurrentUserId(), getCurrentUserUserName(), id);
        return R.ok();
    }

    /**
     * 取消完成
     */
    @PutMapping("/unfinish/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:finish")
    public R<?> unfinishTask(@PathVariable Long id) {
        taskService.unfinishTask(id, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 批量更新状态
     */
    @PutMapping("/status/batch")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> batchUpdateStatus(@RequestBody List<Long> ids, @RequestParam Integer status) {
        taskService.batchUpdateStatus(ids, status, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 暂停任务（进行中 → 已暂停）
     */
    @PutMapping("/pause/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> pauseTask(@PathVariable Long id) {
        taskService.pauseTask(id, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 恢复任务（已暂停 → 进行中）
     */
    @PutMapping("/resume/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> resumeTask(@PathVariable Long id) {
        taskService.resumeTask(id, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 提交任务（进行中 → 待提交）
     */
    @PutMapping("/submit/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> submitTask(@PathVariable Long id) {
        taskService.submitTask(id, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 提交验收（待提交 → 待验收）
     */
    @PutMapping("/accept-submit/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> submitForAccept(@PathVariable Long id) {
        taskService.submitForAccept(id, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 验收驳回（待提交/待验收 → 进行中，需填原因）
     */
    @PutMapping("/reject/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> rejectTask(@PathVariable Long id, @RequestParam(required = false) String reason) {
        taskService.rejectTask(id, reason, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 分配负责人
     */
    @PutMapping("/assign/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:assign")
    public R<?> assignExecutor(@PathVariable Long id, @RequestParam Long executorId,
                              @RequestParam String executorName) {
        actionService.assign(getCurrentUserId(), getCurrentUserUserName(), id, executorId, executorName);
        return R.ok();
    }

    // ==================== 多视图查询 ====================

    /**
     * 获取任务列表视图
     */
    @GetMapping("/view/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getTaskListView(@Valid OaTaskQueryDTO query) {
        List<OaTaskVO> list = taskService.getTaskListView(query);
        return R.ok(list);
    }

    /**
     * 获取看板视图
     */
    @GetMapping("/view/kanban")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getKanbanView(@Valid OaTaskQueryDTO query) {
        long start = System.currentTimeMillis();
        List<KanbanColumnVO> kanban = taskService.getKanbanView(query);
        log.info("[Performance] Kanban view, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(kanban);
    }

    /**
     * 获取甘特图视图
     */
    @GetMapping("/view/gantt")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getGanttView(@Valid OaTaskQueryDTO query) {
        long start = System.currentTimeMillis();
        List<GanttTaskVO> gantt = taskService.getGanttView(query);
        log.info("[Performance] Gantt view, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(gantt);
    }

    /**
     * 获取树形视图
     */
    @GetMapping("/view/tree")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getTreeView(@Valid OaTaskQueryDTO query) {
        long start = System.currentTimeMillis();
        List<TaskTreeVO> tree = taskService.getTreeView(query);
        log.info("[Performance] Tree view, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(tree);
    }

    /**
     * 日历视图（B-P2-04）：按日聚合任务排期。
     */
    @GetMapping("/view/calendar")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getCalendar(@RequestParam(required = false) Long projectId,
                            @RequestParam(required = false) Long ownerId,
                            @DateTimeFormat(pattern = "yyyy-MM-dd") @RequestParam(required = false) LocalDate start,
                            @DateTimeFormat(pattern = "yyyy-MM-dd") @RequestParam(required = false) LocalDate end) {
        List<OaTaskCalendarVO> list = calendarService.calendar(projectId, ownerId, start, end);
        return R.ok(list);
    }

    // ==================== 任务统计 ====================

    /**
     * 获取任务统计
     */
    @GetMapping("/statistics")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getStatistics(@RequestParam(required = false) Long projectId) {
        long start = System.currentTimeMillis();
        OaTaskStatisticsVO stat = taskService.getTaskStatistics(getCurrentUserId(), projectId);
        log.info("[Performance] Task statistics, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(stat);
    }

    /**
     * 获取我的任务统计
     */
    @GetMapping("/statistics/my")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getMyStatistics() {
        long start = System.currentTimeMillis();
        OaTaskStatisticsVO stat = taskService.getMyTaskStatistics(getCurrentUserId());
        log.info("[Performance] My task statistics, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(stat);
    }

    /**
     * 资源负载统计（B-P2-05 人力负载热力图/直方图）
     */
    @GetMapping("/statistics/load")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getLoad(@RequestParam(required = false) Long projectId,
                        @RequestParam(required = false) Long deptId) {
        return R.ok(loadService.load(projectId, deptId));
    }

    // ==================== 任务操作 ====================

    /**
     * 标记任务为已读
     */
    @PutMapping("/read/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> markAsRead(@PathVariable Long id) {
        taskService.markAsRead(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 按人阅读回执清单（P1-06：管理者查看下属阅读情况）
     */
    @GetMapping("/read/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getReadReceipts(@PathVariable Long taskId) {
        return R.ok(taskService.getReadReceipts(taskId));
    }

    /**
     * 复制任务
     */
    @PostMapping("/copy/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:add")
    public R<?> copyTask(@PathVariable Long id,
                         @RequestParam(required = false, defaultValue = "true") Boolean withChildren) {
        Long newId = taskService.copyTask(id, !Boolean.FALSE.equals(withChildren), getCurrentUserId(), getCurrentUserUserName());
        return R.ok(newId);
    }

    /**
     * 移动任务到项目
     */
    @PutMapping("/move/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> moveToProject(@PathVariable Long id, @RequestParam Long projectId,
                              @RequestParam String projectName) {
        taskService.moveToProject(id, projectId, projectName, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 转为子任务
     */
    @PutMapping("/child/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> convertToChildTask(@PathVariable Long id, @RequestParam Long parentId) {
        taskService.convertToChildTask(id, parentId, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 升级为父任务
     */
    @PutMapping("/parent/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> upgradeToParentTask(@PathVariable Long id) {
        taskService.upgradeToParentTask(id, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    // ==================== 子资源查询 ====================

    // ==================== 任务协作者管理 ====================

    /**
     * 添加协作者
     */
    @PostMapping("/teamworker/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> addTeamWorker(@PathVariable Long id, @RequestParam String userIds) {
        taskService.addTeamWorker(id, userIds, getCurrentUserId(), getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 删除协作者
     */
    @DeleteMapping("/teamworker/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> deleteTeamWorker(@PathVariable Long id, @RequestParam Long workerId) {
        taskService.deleteTeamWorker(id, workerId, getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 获取协作者列表
     */
    @GetMapping("/teamworker/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getTeamWorkerList(@PathVariable Long taskId) {
        var workers = taskService.getTeamWorkerList(taskId);
        return R.ok(workers);
    }

    // ==================== 任务前驱/后继关系 ====================

    /**
     * 添加前驱任务
     */
    @PostMapping("/predecessor/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> addPredecessor(@PathVariable Long id, @RequestParam Long predecessorId,
                               @RequestParam(required = false) String depType,
                               @RequestParam(required = false) Integer lagDays) {
        taskService.addPredecessor(id, predecessorId, depType, lagDays, getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 删除前驱任务
     */
    @DeleteMapping("/predecessor/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> deletePredecessor(@PathVariable Long id, @RequestParam Long predecessorId) {
        taskService.deletePredecessor(id, predecessorId);
        return R.ok();
    }

    /**
     * 获取前驱任务列表
     */
    @GetMapping("/predecessor/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getPredecessorList(@PathVariable Long taskId) {
        var predecessors = taskService.getPredecessorList(taskId);
        return R.ok(predecessors);
    }

    /**
     * 添加后继任务
     */
    @PostMapping("/successor/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> addSuccessor(@PathVariable Long id, @RequestParam Long successorId) {
        taskService.addSuccessor(id, successorId, getCurrentUserUserName());
        return R.ok();
    }

    /**
     * 删除后继任务
     */
    @DeleteMapping("/successor/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:edit")
    public R<?> deleteSuccessor(@PathVariable Long id, @RequestParam Long successorId) {
        taskService.deleteSuccessor(id, successorId);
        return R.ok();
    }

    /**
     * 获取后继任务列表
     */
    @GetMapping("/successor/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getSuccessorList(@PathVariable Long taskId) {
        var successors = taskService.getSuccessorList(taskId);
        return R.ok(successors);
    }

    // ==================== 任务收藏 ====================

    /**
     * 获取我的收藏任务
     */
    @GetMapping("/favorites")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getFavorites() {
        long start = System.currentTimeMillis();
        List<OaTaskVO> favorites = taskService.getFavoriteTasks(getCurrentUserId());
        log.info("[Performance] Favorite tasks query, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(favorites);
    }

    /**
     * 收藏任务
     */
    @PostMapping("/{id}/favorite")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:favorite")
    public R<?> addFavorite(@PathVariable Long id) {
        taskService.addFavorite(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 取消收藏任务
     */
    @DeleteMapping("/{id}/favorite")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:task:favorite")
    public R<?> removeFavorite(@PathVariable Long id) {
        taskService.removeFavorite(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 检查任务是否已收藏
     */
    @GetMapping("/{id}/favorite/check")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> checkFavorite(@PathVariable Long id) {
        boolean isFavorite = taskService.isFavorite(id, getCurrentUserId());
        return R.ok(isFavorite);
    }

    }
