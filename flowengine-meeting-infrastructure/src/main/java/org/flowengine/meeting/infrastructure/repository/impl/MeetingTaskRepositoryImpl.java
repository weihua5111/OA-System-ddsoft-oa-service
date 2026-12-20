package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingTask;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingTaskRepository;
import org.flowengine.meeting.infrastructure.mapper.MeetingTaskMapper;
import org.flowengine.meeting.infrastructure.persistence.MeetingTaskPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * MeetingTask 仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class MeetingTaskRepositoryImpl implements MeetingTaskRepository {

    private final MeetingTaskMapper mapper;

    @Override
    public MeetingTask save(MeetingTask entity) {
        MeetingTaskPO po = toPO(entity);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<MeetingTask> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public List<MeetingTask> findByMeetingId(Long meetingId) {
        return mapper.selectList(new LambdaQueryWrapper<MeetingTaskPO>()
                .eq(MeetingTaskPO::getMeetingId, meetingId).eq(MeetingTaskPO::getDelFlag, "0"))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<MeetingTask> findAllForStatistics() {
        return mapper.selectList(new LambdaQueryWrapper<MeetingTaskPO>().eq(MeetingTaskPO::getDelFlag, "0"))
                .stream().map(this::toDomain).toList();
    }


    private MeetingTask toDomain(MeetingTaskPO po) {
        MeetingTask meetingTask = new MeetingTask();
        meetingTask.setId(po.getId());
        meetingTask.setMeetingId(po.getMeetingId());
        meetingTask.setTitle(po.getTitle());
        meetingTask.setAssignee(po.getAssignee());
        meetingTask.setDept(po.getDept());
        meetingTask.setDueDate(po.getDueDate());
        meetingTask.setStatus(po.getStatus());
        meetingTask.setPriority(po.getPriority());
        meetingTask.setSource(po.getSource());
        meetingTask.setDescription(po.getDescription());
        meetingTask.setDoneTime(po.getDoneTime());
        meetingTask.setExternalTaskId(po.getExternalTaskId());
        meetingTask.setTenantId(po.getTenantId());
        meetingTask.setDelFlag(po.getDelFlag());
        meetingTask.setCreateBy(po.getCreateBy());
        meetingTask.setCreateTime(po.getCreateTime());
        meetingTask.setUpdateBy(po.getUpdateBy());
        meetingTask.setUpdateTime(po.getUpdateTime());
        return meetingTask;
    }

    private MeetingTaskPO toPO(MeetingTask meetingTask) {
        MeetingTaskPO po = new MeetingTaskPO();
        po.setId(meetingTask.getId());
        po.setMeetingId(meetingTask.getMeetingId());
        po.setTitle(meetingTask.getTitle());
        po.setAssignee(meetingTask.getAssignee());
        po.setDept(meetingTask.getDept());
        po.setDueDate(meetingTask.getDueDate());
        po.setStatus(meetingTask.getStatus());
        po.setPriority(meetingTask.getPriority());
        po.setSource(meetingTask.getSource());
        po.setDescription(meetingTask.getDescription());
        po.setDoneTime(meetingTask.getDoneTime());
        po.setExternalTaskId(meetingTask.getExternalTaskId());
        po.setDelFlag(meetingTask.getDelFlag() == null ? "0" : meetingTask.getDelFlag());
        return po;
    }
}
