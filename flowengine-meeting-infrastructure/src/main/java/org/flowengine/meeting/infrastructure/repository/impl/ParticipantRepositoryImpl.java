package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.meeting.domain.model.meeting.entity.Participant;
import org.flowengine.meeting.domain.model.meeting.repository.ParticipantRepository;
import org.flowengine.meeting.infrastructure.mapper.ParticipantMapper;
import org.flowengine.meeting.infrastructure.persistence.ParticipantPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Participant 仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class ParticipantRepositoryImpl implements ParticipantRepository {

    private final ParticipantMapper mapper;

    @Override
    public Participant save(Participant entity) {
        ParticipantPO po = toPO(entity);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public List<Participant> saveAll(List<Participant> list) {
        list.forEach(this::save);
        return list;
    }

    @Override
    public List<Participant> findByMeetingId(Long meetingId) {
        return mapper.selectList(new LambdaQueryWrapper<ParticipantPO>()
                .eq(ParticipantPO::getMeetingId, meetingId).eq(ParticipantPO::getDelFlag, "0"))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public Set<String> findNamesByMeetingId(Long meetingId) {
        return mapper.selectList(new LambdaQueryWrapper<ParticipantPO>()
                .select(ParticipantPO::getName)
                .eq(ParticipantPO::getMeetingId, meetingId).eq(ParticipantPO::getDelFlag, "0"))
                .stream().map(ParticipantPO::getName).collect(Collectors.toSet());
    }

    @Override
    public Optional<Participant> findByMeetingIdAndName(Long meetingId, String name) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<ParticipantPO>()
                .eq(ParticipantPO::getMeetingId, meetingId).eq(ParticipantPO::getName, name)
                .eq(ParticipantPO::getDelFlag, "0").last("LIMIT 1"))).map(this::toDomain);
    }

    @Override
    public void markSignin(Long meetingId, String name) {
        ParticipantPO po = mapper.selectOne(new LambdaQueryWrapper<ParticipantPO>()
                .eq(ParticipantPO::getMeetingId, meetingId).eq(ParticipantPO::getName, name)
                .eq(ParticipantPO::getDelFlag, "0").last("LIMIT 1"));
        if (po != null) {
            po.setSignin(true);
            mapper.updateById(po);
        }
    }

    @Override
    public void deleteById(Long id) {
        ParticipantPO po = new ParticipantPO();
        po.setId(id);
        po.setDelFlag("1");
        mapper.updateById(po);
    }


    private Participant toDomain(ParticipantPO po) {
        Participant participant = new Participant();
        participant.setId(po.getId());
        participant.setMeetingId(po.getMeetingId());
        participant.setName(po.getName());
        participant.setDept(po.getDept());
        participant.setRole(po.getRole());
        participant.setReply(po.getReply());
        participant.setSignin(po.getSignin());
        participant.setUserId(po.getUserId());
        participant.setDeptId(po.getDeptId());
        participant.setTenantId(po.getTenantId());
        participant.setDelFlag(po.getDelFlag());
        participant.setCreateBy(po.getCreateBy());
        participant.setCreateTime(po.getCreateTime());
        participant.setUpdateBy(po.getUpdateBy());
        participant.setUpdateTime(po.getUpdateTime());
        return participant;
    }

    private ParticipantPO toPO(Participant participant) {
        ParticipantPO po = new ParticipantPO();
        po.setId(participant.getId());
        po.setMeetingId(participant.getMeetingId());
        po.setName(participant.getName());
        po.setDept(participant.getDept());
        po.setRole(participant.getRole());
        po.setReply(participant.getReply());
        po.setSignin(participant.getSignin());
        po.setUserId(participant.getUserId());
        po.setDeptId(participant.getDeptId());
        po.setTenantId(participant.getTenantId());
        po.setDelFlag(participant.getDelFlag() == null ? "0" : participant.getDelFlag());
        po.setCreateBy(participant.getCreateBy());
        po.setCreateTime(participant.getCreateTime());
        po.setUpdateBy(participant.getUpdateBy());
        po.setUpdateTime(participant.getUpdateTime());
        return po;
    }
}
