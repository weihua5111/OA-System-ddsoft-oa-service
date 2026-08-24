package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.dto.OaTaskSegmentDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskSegmentVO;
import org.flowengine.oaproject.task.application.service.OaTaskSegmentService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSegmentPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskSegmentMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 任务拆分段服务实现（B-P2-06）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskSegmentServiceImpl implements OaTaskSegmentService {

    private final CollabTaskSegmentMapper segmentMapper;

    public OaTaskSegmentServiceImpl(CollabTaskSegmentMapper segmentMapper) {
        this.segmentMapper = segmentMapper;
    }

    @Override
    public List<OaTaskSegmentVO> listByTask(Long taskId) {
        return segmentMapper.selectList(Wrappers.<CollabTaskSegmentPO>lambdaQuery()
                        .eq(CollabTaskSegmentPO::getTaskId, taskId)
                        .eq(CollabTaskSegmentPO::getDelFlag, 0)
                        .orderByAsc(CollabTaskSegmentPO::getSortOrder))
                .stream().map(OaTaskSegmentServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(OaTaskSegmentDTO dto, Long userId) {
        CollabTaskSegmentPO po = new CollabTaskSegmentPO();
        applyDto(po, dto);
        po.setCreateBy(userId);
        po.setCreateTime(java.time.LocalDateTime.now());
        po.setDelFlag(0);
        segmentMapper.insert(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, OaTaskSegmentDTO dto, Long userId) {
        CollabTaskSegmentPO po = getExisting(id);
        applyDto(po, dto);
        segmentMapper.updateById(po);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        CollabTaskSegmentPO po = getExisting(id);
        po.setDelFlag(1);
        segmentMapper.updateById(po);
    }

    private void applyDto(CollabTaskSegmentPO po, OaTaskSegmentDTO dto) {
        if (dto.taskId() != null) {
            po.setTaskId(dto.taskId());
        }
        po.setName(dto.name());
        po.setStartTime(dto.startTime());
        po.setEndTime(dto.endTime());
        if (dto.progress() != null) {
            po.setProgress(dto.progress());
        }
        if (dto.sortOrder() != null) {
            po.setSortOrder(dto.sortOrder());
        }
    }

    private CollabTaskSegmentPO getExisting(Long id) {
        CollabTaskSegmentPO po = segmentMapper.selectById(id);
        if (po == null || java.util.Objects.equals(po.getDelFlag(), 1)) {
            throw new MybatisPlusException("任务拆分不存在: id=" + id);
        }
        return po;
    }

    private static OaTaskSegmentVO toVO(CollabTaskSegmentPO po) {
        return new OaTaskSegmentVO(po.getId(), po.getTaskId(), po.getName(),
                po.getStartTime(), po.getEndTime(), po.getProgress(), po.getSortOrder(),
                po.getCreateTime());
    }
}