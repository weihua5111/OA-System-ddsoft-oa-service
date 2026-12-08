package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.converter.TaskConverter;
import org.flowengine.oaproject.task.application.dto.OaTaskMonitorQueryDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskVO;
import org.flowengine.oaproject.task.application.service.OaTaskMonitorService;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.flowengine.oaproject.task.domain.model.CollabTaskMember;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.model.CollabTaskRisk;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskMemberStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskRiskStorePort;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 上级监控服务实现（B-P2-02）
 *
 * <p>范围过滤（部门 / 成员 / 是否仅风险）+ 关键字 / 状态，返回任务 VO 供上级下钻。
 * 权限维度的"管辖范围"由上层 Sa-Token 注解与调用方入参保证。
 *
 */
@Service
public class OaTaskMonitorServiceImpl implements OaTaskMonitorService {

    private final CollabTaskStorePort taskPort;
    private final CollabTaskRiskStorePort riskPort;
    private final CollabTaskMemberStorePort memberPort;
    private final OaTaskPermService taskPermService;

    public OaTaskMonitorServiceImpl(CollabTaskStorePort taskPort,
                                    CollabTaskRiskStorePort riskPort,
                                    CollabTaskMemberStorePort memberPort,
                                    OaTaskPermService taskPermService) {
        this.taskPort = taskPort;
        this.riskPort = riskPort;
        this.memberPort = memberPort;
        this.taskPermService = taskPermService;
    }

    @Override
    public IPage<OaTaskVO> monitorPage(OaTaskMonitorQueryDTO query) {
        long current = Math.max(1, query.pageNo());
        long size = Math.max(1, Math.min(200, query.pageSize()));

        // 数据范围：SYSTEM/LEADER 可全量下钻；普通成员只能看到自己参与（负责人/创建人/成员）的任务
        Long currentUser = LoginHelper.getUserId();
        boolean privileged = OaTaskPermService.ROLE_SYSTEM.equals(taskPermService.roleOf(currentUser))
                || OaTaskPermService.ROLE_LEADER.equals(taskPermService.roleOf(currentUser));
        Set<Long> visibleTaskIds = null;
        if (!privileged) {
            visibleTaskIds = visibleTaskIds(currentUser);
            if (visibleTaskIds.isEmpty()) {
                return new Page<>(current, size, 0);
            }
        }

        // riskOnly：先取存在待处理风险的任务集合作为过滤范围
        Set<Long> riskTaskIds = null;
        if (query.riskOnly() != null && query.riskOnly() == 1) {
            List<CollabTaskRisk> risks = riskPort.selectList(Wrappers.<CollabTaskRisk>query()
                    .eq("del_flag", 0)
                    .eq("status", OaTaskConstants.RISK_STATUS_PENDING));
            riskTaskIds = risks.stream().map(CollabTaskRisk::getTaskId).collect(Collectors.toSet());
            // 无任何风险任务时直接返回空页，避免 IN () 非法 SQL
            if (riskTaskIds.isEmpty()) {
                return new Page<>(current, size, 0);
            }
        }

        Page<CollabTask> page = new Page<>(current, size);
        taskPort.selectPage(page, Wrappers.<CollabTask>query()
                .eq(query.deptId() != null, "dept_id", query.deptId())
                .eq(query.memberId() != null, "owner_id", query.memberId())
                .eq(query.status() != null, "status", query.status())
                .in(riskTaskIds != null, "id", riskTaskIds)
                .in(visibleTaskIds != null, "id", visibleTaskIds)
                .and(query.keyword() != null && !query.keyword().isBlank(),
                        w -> w.like("title", query.keyword())
                                .or().like("task_no", query.keyword()))
                .orderByDesc("priority")
                .orderByAsc("due_date"));

        List<OaTaskVO> records = page.getRecords().stream()
                .map(TaskConverter::toVO)
                .collect(Collectors.toList());
        Page<OaTaskVO> result = new Page<>(current, size, page.getTotal());
        result.setRecords(records);
        return result;
    }

    /** 普通成员可见任务集合：本人负责、本人创建，或已登记为任务成员的任务。 */
    private Set<Long> visibleTaskIds(Long userId) {
        Set<Long> ids = new HashSet<>();
        if (userId == null) {
            return ids;
        }
        memberPort.selectList(Wrappers.<CollabTaskMember>query()
                        .eq("user_id", userId))
                .forEach(m -> ids.add(m.getTaskId()));
        taskPort.selectList(Wrappers.<CollabTask>query()
                        .eq("del_flag", 0)
                        .and(w -> w.eq("owner_id", userId)
                                .or().eq("creator_id", userId)
                                .or().eq("create_by", userId)))
                .forEach(t -> ids.add(t.getId()));
        return ids;
    }
}