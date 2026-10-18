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
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskMemberPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRiskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMemberMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskRiskMapper;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 上级监控服务实现（B-P2-02）
 *
 * <p>范围过滤（部门 / 成员 / 是否仅风险）+ 关键字 / 状态，返回任务 VO 供上级下钻。
 * 权限维度的"管辖范围"由上层 Sa-Token 注解与调用方入参保证。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskMonitorServiceImpl implements OaTaskMonitorService {

    private final CollabTaskMapper taskMapper;
    private final CollabTaskRiskMapper riskMapper;
    private final CollabTaskMemberMapper memberMapper;
    private final OaTaskPermService taskPermService;

    public OaTaskMonitorServiceImpl(CollabTaskMapper taskMapper,
                                    CollabTaskRiskMapper riskMapper,
                                    CollabTaskMemberMapper memberMapper,
                                    OaTaskPermService taskPermService) {
        this.taskMapper = taskMapper;
        this.riskMapper = riskMapper;
        this.memberMapper = memberMapper;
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
            List<CollabTaskRiskPO> risks = riskMapper.selectList(Wrappers.<CollabTaskRiskPO>lambdaQuery()
                    .eq(CollabTaskRiskPO::getDelFlag, 0)
                    .eq(CollabTaskRiskPO::getStatus, OaTaskConstants.RISK_STATUS_PENDING));
            riskTaskIds = risks.stream().map(CollabTaskRiskPO::getTaskId).collect(Collectors.toSet());
            // 无任何风险任务时直接返回空页，避免 IN () 非法 SQL
            if (riskTaskIds.isEmpty()) {
                return new Page<>(current, size, 0);
            }
        }

        Page<CollabTaskPO> page = new Page<>(current, size);
        taskMapper.selectPage(page, Wrappers.<CollabTaskPO>lambdaQuery()
                .eq(query.deptId() != null, CollabTaskPO::getDeptId, query.deptId())
                .eq(query.memberId() != null, CollabTaskPO::getOwnerId, query.memberId())
                .eq(query.status() != null, CollabTaskPO::getStatus, query.status())
                .in(riskTaskIds != null, CollabTaskPO::getId, riskTaskIds)
                .in(visibleTaskIds != null, CollabTaskPO::getId, visibleTaskIds)
                .and(query.keyword() != null && !query.keyword().isBlank(),
                        w -> w.like(CollabTaskPO::getTitle, query.keyword())
                                .or().like(CollabTaskPO::getTaskNo, query.keyword()))
                .orderByDesc(CollabTaskPO::getPriority)
                .orderByAsc(CollabTaskPO::getDueDate));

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
        memberMapper.selectList(Wrappers.<CollabTaskMemberPO>lambdaQuery()
                        .eq(CollabTaskMemberPO::getUserId, userId))
                .forEach(m -> ids.add(m.getTaskId()));
        taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                        .eq(CollabTaskPO::getDelFlag, 0)
                        .and(w -> w.eq(CollabTaskPO::getOwnerId, userId)
                                .or().eq(CollabTaskPO::getCreatorId, userId)
                                .or().eq(CollabTaskPO::getCreateBy, userId)))
                .forEach(t -> ids.add(t.getId()));
        return ids;
    }
}