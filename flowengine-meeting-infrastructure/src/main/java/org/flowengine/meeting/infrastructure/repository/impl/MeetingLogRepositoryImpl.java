package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingLog;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingLogRepository;
import org.flowengine.meeting.infrastructure.mapper.MeetingLogMapper;
import org.flowengine.meeting.infrastructure.persistence.MeetingLogPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * MeetingLog 仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class MeetingLogRepositoryImpl implements MeetingLogRepository {

    private final MeetingLogMapper mapper;

    @Override
    public void save(MeetingLog log) {
        mapper.insert(toPO(log));
    }

    @Override
    public List<MeetingLog> findByMeetingId(Long meetingId) {
        return mapper.selectList(new LambdaQueryWrapper<MeetingLogPO>()
                .eq(MeetingLogPO::getMeetingId, meetingId).eq(MeetingLogPO::getDelFlag, "0")
                .orderByAsc(MeetingLogPO::getCreateTime)).stream().map(this::toDomain).toList();
    }

    @Override
    public List<MeetingLog> findByMeetingIds(List<Long> meetingIds) {
        if (meetingIds == null || meetingIds.isEmpty()) return List.of();
        return mapper.selectList(new LambdaQueryWrapper<MeetingLogPO>()
                .in(MeetingLogPO::getMeetingId, meetingIds).eq(MeetingLogPO::getDelFlag, "0")
                .orderByAsc(MeetingLogPO::getCreateTime)).stream().map(this::toDomain).toList();
    }


    private MeetingLog toDomain(MeetingLogPO po) {
        MeetingLog meetingLog = new MeetingLog();
        meetingLog.setId(po.getId());
        meetingLog.setMeetingId(po.getMeetingId());
        meetingLog.setAction(po.getAction());
        meetingLog.setOperator(po.getOperator());
        meetingLog.setDetail(po.getDetail());
        meetingLog.setTenantId(po.getTenantId());
        meetingLog.setDelFlag(po.getDelFlag());
        meetingLog.setCreateBy(po.getCreateBy());
        meetingLog.setCreateTime(po.getCreateTime());
        meetingLog.setUpdateBy(po.getUpdateBy());
        meetingLog.setUpdateTime(po.getUpdateTime());
        return meetingLog;
    }

    private MeetingLogPO toPO(MeetingLog meetingLog) {
        MeetingLogPO po = new MeetingLogPO();
        po.setId(meetingLog.getId());
        po.setMeetingId(meetingLog.getMeetingId());
        po.setAction(meetingLog.getAction());
        po.setOperator(meetingLog.getOperator());
        po.setDetail(meetingLog.getDetail());
        po.setDelFlag(meetingLog.getDelFlag() == null ? "0" : meetingLog.getDelFlag());
        return po;
    }
}
