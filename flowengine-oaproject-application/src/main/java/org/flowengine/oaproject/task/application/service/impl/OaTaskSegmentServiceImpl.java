package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.dto.OaTaskSegmentDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskSegmentVO;
import org.flowengine.oaproject.task.application.service.OaTaskSegmentService;
import org.flowengine.oaproject.task.domain.model.CollabTaskSegment;
import org.flowengine.oaproject.task.domain.repository.CollabTaskSegmentStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 任务拆分段服务实现（B-P2-06）
 *
 */
@Service
public class OaTaskSegmentServiceImpl implements OaTaskSegmentService {

    private final CollabTaskSegmentStorePort segmentPort;

    public OaTaskSegmentServiceImpl(CollabTaskSegmentStorePort segmentPort) {
        this.segmentPort = segmentPort;
    }

    @Override
    public List<OaTaskSegmentVO> listByTask(Long taskId) {
        return segmentPort.selectList(Wrappers.<CollabTaskSegment>query()
                        .eq("task_id", taskId)
                        .eq("del_flag", 0)
                        .orderByAsc("sort_order"))
                .stream().map(OaTaskSegmentServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(OaTaskSegmentDTO dto, Long userId) {
        CollabTaskSegment po = segmentPort.create();
        applyDto(po, dto);
        po.setCreateBy(userId);
        po.setCreateTime(java.time.LocalDateTime.now());
        po.setDelFlag(0);
        segmentPort.insert(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, OaTaskSegmentDTO dto, Long userId) {
        CollabTaskSegment po = getExisting(id);
        applyDto(po, dto);
        segmentPort.updateById(po);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        CollabTaskSegment po = getExisting(id);
        po.setDelFlag(1);
        segmentPort.updateById(po);
    }

    private void applyDto(CollabTaskSegment po, OaTaskSegmentDTO dto) {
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

    private CollabTaskSegment getExisting(Long id) {
        CollabTaskSegment po = segmentPort.selectById(id);
        if (po == null || java.util.Objects.equals(po.getDelFlag(), 1)) {
            throw new MybatisPlusException("任务拆分不存在: id=" + id);
        }
        return po;
    }

    private static OaTaskSegmentVO toVO(CollabTaskSegment po) {
        return new OaTaskSegmentVO(po.getId(), po.getTaskId(), po.getName(),
                po.getStartTime(), po.getEndTime(), po.getProgress(), po.getSortOrder(),
                po.getCreateTime());
    }
}