package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskRiskVO;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskRiskService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.CollabTaskDependency;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.model.CollabTaskRisk;
import org.flowengine.oaproject.task.domain.repository.CollabTaskDependencyStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskRiskStorePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 任务风险事件服务实现（B-P2-01）
 *
 * <p>风险识别：逾期(overdue)/滞后(lagging)/久未更新(stale)/阻塞(blocking)；
 * 由 {@link OaTaskRiskScanTask} 定时触发 {@link #scanRisks()} 自动落库。
 *
 */
@Service
public class OaTaskRiskServiceImpl implements OaTaskRiskService {

    private static final Logger log = LoggerFactory.getLogger(OaTaskRiskServiceImpl.class);

    private final CollabTaskStorePort taskPort;
    private final CollabTaskRiskStorePort riskPort;
    private final CollabTaskDependencyStorePort dependencyPort;
    private final OaTaskLogService taskLogService;

    public OaTaskRiskServiceImpl(CollabTaskStorePort taskPort,
                                 CollabTaskRiskStorePort riskPort,
                                 CollabTaskDependencyStorePort dependencyPort,
                                 OaTaskLogService taskLogService) {
        this.taskPort = taskPort;
        this.riskPort = riskPort;
        this.dependencyPort = dependencyPort;
        this.taskLogService = taskLogService;
    }

    @Override
    public IPage<OaTaskRiskVO> listRisk(Long taskId, Integer status, String riskType,
                                        long pageNo, long pageSize) {
        long current = Math.max(1, pageNo);
        long size = Math.max(1, Math.min(200, pageSize));
        Page<CollabTaskRisk> page = new Page<>(current, size);
        riskPort.selectPage(page, Wrappers.<CollabTaskRisk>query()
                .eq("del_flag", 0)
                .eq(taskId != null, "task_id", taskId)
                .eq(status != null, "status", status)
                .eq(riskType != null && !riskType.isBlank(), "risk_type", riskType)
                .orderByDesc("id"));
        Page<OaTaskRiskVO> result = new Page<>(current, size, page.getTotal());
        result.setRecords(page.getRecords().stream()
                .map(OaTaskRiskServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void urge(Long id, String comment, Long userId, String userName) {
        CollabTaskRisk po = getExisting(id);
        po.setStatus(OaTaskConstants.RISK_STATUS_URGED);
        po.setUrgeBy(userId);
        po.setUrgeName(userName);
        po.setUrgeComment(comment);
        po.setUrgeTime(LocalDateTime.now());
        riskPort.updateById(po);
        // 补操作日志：催办
        taskLogService.record(po.getTaskId(), "urge", "催办", null, comment, userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resolve(Long id, Long userId) {
        CollabTaskRisk po = getExisting(id);
        // 先捕获处置前状态，供操作日志 before/after 展示
        String before = statusName(po.getStatus());
        po.setStatus(OaTaskConstants.RISK_STATUS_SOLVED);
        po.setSolveBy(userId);
        po.setSolveTime(LocalDateTime.now());
        riskPort.updateById(po);
        // 补操作日志：风险处置
        taskLogService.record(po.getTaskId(), "risk", "风险处置", before, "已解决",
                userId, LoginHelper.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int scanRisks() {
        // 1. 拉取全部未终结任务（已完成/已取消/已结束视为无风险；del_flag 由 @TableLogic 自动过滤）
        List<CollabTask> active = taskPort.selectList(Wrappers.<CollabTask>query()
                .notIn("status",
                        OaTaskStatus.COMPLETED, OaTaskStatus.CANCELLED, OaTaskStatus.CLOSED));
        if (active.isEmpty()) {
            return 0;
        }
        // 2. 预取全部未完结前驱依赖，用于阻塞判定：当前任务 occurs 依赖 targetTaskId 且其未完成
        Set<Long> activeIds = active.stream().map(CollabTask::getId).collect(Collectors.toSet());
        List<CollabTaskDependency> deps = dependencyPort.selectList(Wrappers.<CollabTaskDependency>query()
                .in("task_id", activeIds));
        // 未完结任务集合，判断前驱是否完成用
        Set<Long> unfinishedIds = new HashSet<>(activeIds);
        // 每任务存在的待处理风险(taskId+type)，用于幂等
        LocalDateTime now = LocalDateTime.now();
        // 一次性批量预载本批次全部任务已有的待处理风险键，避免每个风险类型各查一次库(4N→1)
        Set<String> pendingKeys = riskPort.selectList(Wrappers.<CollabTaskRisk>query()
                        .in("task_id", activeIds)
                        .eq("status", OaTaskConstants.RISK_STATUS_PENDING)
                        .eq("del_flag", 0))
                .stream()
                .map(r -> r.getTaskId() + "#" + r.getRiskType())
                .collect(Collectors.toSet());
        int created = 0;
        for (CollabTask task : active) {
            created += createIfMissing(task, deps, unfinishedIds, pendingKeys, now);
        }
        if (created > 0) {
            log.info("[B-P2-01] Risk scan finished, created={}", created);
        }
        return created;
    }

    /**
     * 针对单个任务识别各类型风险，存在同类型待处理风险则跳过（幂等）。
     *
     * @return 本次实际新建的风险事件数
     */
    private int createIfMissing(CollabTask task, List<CollabTaskDependency> deps,
                                Set<Long> unfinishedIds, Set<String> pendingKeys, LocalDateTime now) {
        Long taskId = task.getId();
        int created = 0;
        // 逾期
        if (task.getDueDate() != null && task.getDueDate().isBefore(now)) {
            int days = (int) Duration.between(task.getDueDate(), now).toDays();
            if (insertRisk(task, OaTaskConstants.RISK_TYPE_OVERDUE,
                    riskLevelByDays(days), "任务逾期 " + Math.max(0, days) + " 天未完成", Math.max(0, days), pendingKeys)) {
                created++;
            }
        }
        // 滞后
        if (task.getPlanEnd() != null && task.getPlanEnd().isBefore(now)
                && (task.getProgress() == null || task.getProgress() < 100)) {
            int days = (int) Duration.between(task.getPlanEnd(), now).toDays();
            if (insertRisk(task, OaTaskConstants.RISK_TYPE_LAGGING,
                    riskLevelByDays(days), "计划已滞后 " + Math.max(0, days) + " 天，进度未达 100%", Math.max(0, days), pendingKeys)) {
                created++;
            }
        }
        // 久未更新
        if (Objects.equals(task.getStatus(), OaTaskStatus.IN_PROGRESS)
                && task.getUpdateTime() != null
                && task.getUpdateTime().plusDays(OaTaskConstants.STALE_DAYS_THRESHOLD).isBefore(now)) {
            int days = (int) Duration.between(task.getUpdateTime(), now).toDays();
            if (insertRisk(task, OaTaskConstants.RISK_TYPE_STALE,
                    OaTaskConstants.RISK_LEVEL_MEDIUM, "任务久未更新（" + Math.max(0, days) + " 天）", 0, pendingKeys)) {
                created++;
            }
        }
        // 阻塞：未开始但存在未完成前驱
        boolean pending = Objects.equals(task.getStatus(), OaTaskStatus.PENDING);
        if (pending && hasUnfinishedPredecessor(taskId, deps, unfinishedIds)) {
            if (insertRisk(task, OaTaskConstants.RISK_TYPE_BLOCKING,
                    OaTaskConstants.RISK_LEVEL_HIGH, "任务被未完成的前驱任务阻塞", 0, pendingKeys)) {
                created++;
            }
        }
        return created;
    }

    /**
     * 判断当前任务是否存在未完成前驱（依赖 target_task_id 仍处于未终结状态）。
     */
    private boolean hasUnfinishedPredecessor(Long taskId, List<CollabTaskDependency> deps,
                                             Set<Long> unfinishedIds) {
        for (CollabTaskDependency dep : deps) {
            if (Objects.equals(dep.getTaskId(), taskId)
                    && unfinishedIds.contains(dep.getTargetTaskId())
                    && !Objects.equals(dep.getTaskId(), dep.getTargetTaskId())) {
                return true;
            }
        }
        return false;
    }

    private int riskLevelByDays(int days) {
        if (days >= 7) {
            return OaTaskConstants.RISK_LEVEL_HIGH;
        }
        return days >= 3 ? OaTaskConstants.RISK_LEVEL_MEDIUM : OaTaskConstants.RISK_LEVEL_LOW;
    }

    /**
     * 幂等插入：若该任务已存在同类型待处理风险则跳过(改为基于批量预载键集合内存判定，消除每次扫描的 N+1 查询)。
     *
     * @param pendingKeys 预先批量加载的「taskId#riskType」待处理风险键集合；插入成功后同步补充，保证单批次内幂等
     * @return 是否实际新建了风险事件
     */
    private boolean insertRisk(CollabTask task, String riskType, int level,
                               String description, int overdueDays, Set<String> pendingKeys) {
        String key = task.getId() + "#" + riskType;
        if (pendingKeys.contains(key)) {
            return false;
        }
        CollabTaskRisk po = riskPort.create();
        po.setTaskId(task.getId());
        po.setTaskTitle(task.getTitle());
        po.setRootId(task.getRootId());
        po.setRiskType(riskType);
        po.setRiskLevel(level);
        po.setDescription(description);
        po.setStatus(OaTaskConstants.RISK_STATUS_PENDING);
        po.setOverdueDays(Math.max(0, overdueDays));
        po.setScanTime(LocalDateTime.now());
        po.setCreateBy(task.getOwnerId());
        po.setDelFlag(0);
        riskPort.insert(po);
        pendingKeys.add(key);
        return true;
    }

    private CollabTaskRisk getExisting(Long id) {
        CollabTaskRisk po = riskPort.selectById(id);
        if (po == null || Objects.equals(po.getDelFlag(), 1)) {
            throw new MybatisPlusException("风险事件不存在: id=" + id);
        }
        return po;
    }

    private static OaTaskRiskVO toVO(CollabTaskRisk po) {
        return new OaTaskRiskVO(
                po.getId(), po.getTaskId(), po.getTaskTitle(), po.getRootId(),
                po.getRiskType(), riskTypeName(po.getRiskType()),
                po.getRiskLevel(), po.getDescription(), po.getStatus(),
                statusName(po.getStatus()), po.getOverdueDays(), po.getScanTime(),
                po.getUrgeBy(), po.getUrgeName(), po.getUrgeComment(), po.getUrgeTime(),
                po.getSolveBy(), po.getSolveTime(), po.getCreateTime());
    }

    private static String riskTypeName(String type) {
        if (type == null) {
            return "";
        }
        return switch (type) {
            case OaTaskConstants.RISK_TYPE_OVERDUE -> "逾期";
            case OaTaskConstants.RISK_TYPE_LAGGING -> "滞后";
            case OaTaskConstants.RISK_TYPE_STALE -> "久未更新";
            case OaTaskConstants.RISK_TYPE_BLOCKING -> "阻塞";
            default -> type;
        };
    }

    private static String statusName(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case OaTaskConstants.RISK_STATUS_PENDING -> "待处理";
            case OaTaskConstants.RISK_STATUS_URGED -> "已督办";
            case OaTaskConstants.RISK_STATUS_SOLVED -> "已解决";
            default -> "未知";
        };
    }
}