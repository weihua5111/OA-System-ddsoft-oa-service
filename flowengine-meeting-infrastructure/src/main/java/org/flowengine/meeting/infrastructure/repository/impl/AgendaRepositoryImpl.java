package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.meeting.domain.model.meeting.entity.Agenda;
import org.flowengine.meeting.domain.model.meeting.repository.AgendaRepository;
import org.flowengine.meeting.infrastructure.mapper.AgendaMapper;
import org.flowengine.meeting.infrastructure.persistence.AgendaPO;
import org.springframework.stereotype.Repository;

import org.flowengine.meeting.domain.model.meeting.valueobject.MeetingFile;
import java.util.List;
import java.util.Optional;

/**
 * Agenda 仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class AgendaRepositoryImpl implements AgendaRepository {

    private final AgendaMapper mapper;

    @Override
    public Agenda save(Agenda entity) {
        AgendaPO po = toPO(entity);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<Agenda> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public List<Agenda> findByMeetingId(Long meetingId) {
        return mapper.selectList(new LambdaQueryWrapper<AgendaPO>()
                .eq(AgendaPO::getMeetingId, meetingId).eq(AgendaPO::getDelFlag, "0")
                .orderByAsc(AgendaPO::getSort)).stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        AgendaPO po = new AgendaPO();
        po.setId(id);
        po.setDelFlag("1");
        mapper.updateById(po);
    }

    @Override
    public void saveAll(List<Agenda> agendas) {
        agendas.forEach(this::save);
    }


    private Agenda toDomain(AgendaPO po) {
        Agenda agenda = new Agenda();
        agenda.setId(po.getId());
        agenda.setMeetingId(po.getMeetingId());
        agenda.setSort(po.getSort());
        agenda.setTitle(po.getTitle());
        agenda.setSpeaker(po.getSpeaker());
        agenda.setDept(po.getDept());
        agenda.setMinutes(po.getMinutes());
        agenda.setConclusion(po.getConclusion());
        agenda.setDone(po.getDone());
        agenda.setFiles(po.getFiles() == null ? List.of() : JsonUtils.parseArray(po.getFiles(), MeetingFile.class));
        agenda.setTenantId(po.getTenantId());
        agenda.setDelFlag(po.getDelFlag());
        agenda.setCreateBy(po.getCreateBy());
        agenda.setCreateTime(po.getCreateTime());
        agenda.setUpdateBy(po.getUpdateBy());
        agenda.setUpdateTime(po.getUpdateTime());
        return agenda;
    }

    private AgendaPO toPO(Agenda agenda) {
        AgendaPO po = new AgendaPO();
        po.setId(agenda.getId());
        po.setMeetingId(agenda.getMeetingId());
        po.setSort(agenda.getSort());
        po.setTitle(agenda.getTitle());
        po.setSpeaker(agenda.getSpeaker());
        po.setDept(agenda.getDept());
        po.setMinutes(agenda.getMinutes());
        po.setConclusion(agenda.getConclusion());
        po.setDone(agenda.getDone());
        po.setFiles(JsonUtils.toJsonString(agenda.getFiles()));
        po.setDelFlag(agenda.getDelFlag() == null ? "0" : agenda.getDelFlag());
        return po;
    }
}
