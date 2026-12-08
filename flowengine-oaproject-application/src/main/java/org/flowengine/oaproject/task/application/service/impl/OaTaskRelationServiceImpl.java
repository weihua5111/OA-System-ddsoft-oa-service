package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskRelationCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRelationVO;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskRelationService;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.model.CollabTaskRelation;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskRelationStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 关联单据服务实现（B-P4-03）
 *
 */
@Service
public class OaTaskRelationServiceImpl implements OaTaskRelationService {

    private final CollabTaskRelationStorePort relationPort;
    private final CollabTaskStorePort taskPort;
    private final OaTaskLogService taskLogService;

    public OaTaskRelationServiceImpl(CollabTaskRelationStorePort relationPort,
                                     CollabTaskStorePort taskPort,
                                     OaTaskLogService taskLogService) {
        this.relationPort = relationPort;
        this.taskPort = taskPort;
        this.taskLogService = taskLogService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long add(OaTaskRelationCreateDTO dto, Long userId) {
        if (dto.createTaskId() == null || dto.relationType() == null || dto.relationType().isBlank()) {
            throw new MybatisPlusException("任务与关联类型不能为空");
        }
        CollabTaskRelation po = relationPort.create();
        po.setTaskId(dto.createTaskId());
        po.setTargetTaskId(dto.targetTaskId());
        po.setTargetType(dto.targetType() == null ? "task" : dto.targetType());
        po.setExternalNo(dto.externalNo());
        po.setExternalType(dto.externalType());
        po.setRelationType(dto.relationType());
        po.setRemark(dto.remark());
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        relationPort.insert(po);
        // 补操作日志：新增关联
        taskLogService.record(dto.createTaskId(), "relation", "新增关联", null, dto.relationType(),
                userId, LoginHelper.getUsername());
        return po.getId();
    }

    @Override
    public List<OaTaskRelationVO> list(Long taskId) {
        List<CollabTaskRelation> pos = relationPort.selectList(Wrappers.<CollabTaskRelation>query()
                .eq("task_id", taskId)
                .orderByDesc("create_time"));
        // 预取 task 类型关联的目标任务标题
        List<Long> targetIds = pos.stream()
                .filter(p -> "task".equals(p.getTargetType()) && p.getTargetTaskId() != null)
                .map(CollabTaskRelation::getTargetTaskId)
                .distinct().collect(Collectors.toList());
        Map<Long, String> titleMap = targetIds.isEmpty() ? Map.of()
                : taskPort.selectBatchIds(targetIds).stream()
                .collect(Collectors.toMap(CollabTask::getId, CollabTask::getTitle, (a, b) -> a));

        return pos.stream().map(p -> new OaTaskRelationVO(p.getId(), p.getTaskId(), p.getTargetTaskId(),
                titleMap.get(p.getTargetTaskId()), p.getTargetType(), p.getExternalNo(),
                p.getExternalType(), p.getRelationType(), p.getRemark(), p.getCreateTime()))
                .collect(Collectors.toList());
    }

    @Override
    public void delete(Long id) {
        // 先取关联类型，删除成功后补操作日志（操作人取登录态）
        CollabTaskRelation po = relationPort.selectById(id);
        relationPort.deleteById(id);
        if (po != null) {
            taskLogService.record(po.getTaskId(), "relation", "删除关联", po.getRelationType(), null,
                    LoginHelper.getUserId(), LoginHelper.getUsername());
        }
    }
}