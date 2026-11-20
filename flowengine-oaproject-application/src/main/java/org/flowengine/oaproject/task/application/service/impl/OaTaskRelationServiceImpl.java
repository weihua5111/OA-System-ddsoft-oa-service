package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskRelationCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRelationVO;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskRelationService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRelationPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskRelationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 关联单据服务实现（B-P4-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskRelationServiceImpl implements OaTaskRelationService {

    private final CollabTaskRelationMapper relationMapper;
    private final CollabTaskMapper taskMapper;
    private final OaTaskLogService taskLogService;

    public OaTaskRelationServiceImpl(CollabTaskRelationMapper relationMapper,
                                     CollabTaskMapper taskMapper,
                                     OaTaskLogService taskLogService) {
        this.relationMapper = relationMapper;
        this.taskMapper = taskMapper;
        this.taskLogService = taskLogService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long add(OaTaskRelationCreateDTO dto, Long userId) {
        if (dto.createTaskId() == null || dto.relationType() == null || dto.relationType().isBlank()) {
            throw new MybatisPlusException("任务与关联类型不能为空");
        }
        CollabTaskRelationPO po = new CollabTaskRelationPO();
        po.setTaskId(dto.createTaskId());
        po.setTargetTaskId(dto.targetTaskId());
        po.setTargetType(dto.targetType() == null ? "task" : dto.targetType());
        po.setExternalNo(dto.externalNo());
        po.setExternalType(dto.externalType());
        po.setRelationType(dto.relationType());
        po.setRemark(dto.remark());
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        relationMapper.insert(po);
        // 20261120-chenweihua 补操作日志：新增关联
        taskLogService.record(dto.createTaskId(), "relation", "新增关联", null, dto.relationType(),
                userId, LoginHelper.getUsername());
        return po.getId();
    }

    @Override
    public List<OaTaskRelationVO> list(Long taskId) {
        List<CollabTaskRelationPO> pos = relationMapper.selectList(Wrappers.<CollabTaskRelationPO>lambdaQuery()
                .eq(CollabTaskRelationPO::getTaskId, taskId)
                .orderByDesc(CollabTaskRelationPO::getCreateTime));
        // 预取 task 类型关联的目标任务标题
        List<Long> targetIds = pos.stream()
                .filter(p -> "task".equals(p.getTargetType()) && p.getTargetTaskId() != null)
                .map(CollabTaskRelationPO::getTargetTaskId)
                .distinct().collect(Collectors.toList());
        Map<Long, String> titleMap = targetIds.isEmpty() ? Map.of()
                : taskMapper.selectBatchIds(targetIds).stream()
                .collect(Collectors.toMap(CollabTaskPO::getId, CollabTaskPO::getTitle, (a, b) -> a));

        return pos.stream().map(p -> new OaTaskRelationVO(p.getId(), p.getTaskId(), p.getTargetTaskId(),
                titleMap.get(p.getTargetTaskId()), p.getTargetType(), p.getExternalNo(),
                p.getExternalType(), p.getRelationType(), p.getRemark(), p.getCreateTime()))
                .collect(Collectors.toList());
    }

    @Override
    public void delete(Long id) {
        // 20261120-chenweihua 先取关联类型，删除成功后补操作日志（操作人取登录态）
        CollabTaskRelationPO po = relationMapper.selectById(id);
        relationMapper.deleteById(id);
        if (po != null) {
            taskLogService.record(po.getTaskId(), "relation", "删除关联", po.getRelationType(), null,
                    LoginHelper.getUserId(), LoginHelper.getUsername());
        }
    }
}