package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.meeting.application.dto.AgendaSaveDTO;
import org.flowengine.meeting.application.dto.ParticipantAddDTO;
import org.flowengine.meeting.application.dto.ParticipantInput;
import org.flowengine.meeting.application.vo.AddedVO;
import org.flowengine.meeting.application.vo.AgendaVO;
import org.flowengine.meeting.domain.model.meeting.entity.Agenda;
import org.flowengine.meeting.domain.model.meeting.entity.Meeting;
import org.flowengine.meeting.domain.model.meeting.entity.Participant;
import org.flowengine.meeting.domain.model.meeting.repository.AgendaRepository;
import org.flowengine.meeting.domain.model.meeting.repository.ParticipantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 议程与参与人应用服务。议程删除后重排序号、参与人按姓名去重，均为前端既定口径。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class AgendaAppService {

    private final AgendaRepository agendaRepository;
    private final ParticipantRepository participantRepository;
    private final MeetingGuard guard;
    private final MeetingLogWriter logWriter;
    private final MeetingAssembler assembler;

    /** 议程新增/编辑合一，id 判定；保存后重排使序号连续。 */
    public AgendaVO save(AgendaSaveDTO dto) {
        Meeting meeting = guard.writable(dto.meetingId());
        if (dto.title() == null || dto.title().isBlank()) {
            throw new ServiceException("议题标题不能为空");
        }
        Agenda agenda = dto.id() == null ? new Agenda() : findAgenda(dto.id());
        agenda.setMeetingId(dto.meetingId());
        agenda.setSort(dto.sort() == null ? nextSort(dto.meetingId()) : dto.sort());
        agenda.setTitle(dto.title());
        agenda.setSpeaker(dto.speaker());
        agenda.setDept(dto.dept());
        agenda.setMinutes(dto.minutes() == null ? 15 : dto.minutes());
        agenda.setConclusion(dto.conclusion());
        agenda.setDone(dto.done() != null && dto.done());
        agenda.setFiles(MeetingCodec.files(dto.files()));
        Agenda saved = agendaRepository.save(agenda);
        resort(dto.meetingId());
        logWriter.append(dto.meetingId(), "保存议题", "保存议题：" + dto.title());
        return assembler.agenda(saved);
    }

    /** 删除议题并重排剩余序号，保持 1..n 连续。 */
    public void remove(Long id, Long meetingId) {
        guard.writable(meetingId);
        findAgenda(id);
        agendaRepository.deleteById(id);
        resort(meetingId);
        logWriter.append(meetingId, "删除议题", "删除议题 id=" + id);
    }

    /** 批量添加参与人，按姓名去重，只插入库中尚不存在的姓名，返回实际新增数。 */
    public AddedVO addParticipants(ParticipantAddDTO dto) {
        guard.writable(dto.meetingId());
        if (dto.list() == null || dto.list().isEmpty()) {
            return new AddedVO(0);
        }
        List<Participant> toSave = new ArrayList<>();
        Set<String> knownNames = participantRepository.findNamesByMeetingId(dto.meetingId());
        for (ParticipantInput input : dto.list()) {
            if (input.name() == null || input.name().isBlank()) {
                continue;
            }
            // add 返回 false 表示该姓名已在库中或本批次重复，统一跳过，实现去重
            if (!knownNames.add(input.name())) {
                continue;
            }
            Participant p = new Participant();
            p.setMeetingId(dto.meetingId());
            p.setName(input.name());
            p.setDept(input.dept());
            p.setRole(input.role() == null ? "member" : input.role());
            toSave.add(p);
        }
        List<Participant> saved = participantRepository.saveAll(toSave);
        if (!saved.isEmpty()) {
            logWriter.append(dto.meetingId(), "添加参与人", "新增参与人 " + saved.size() + " 人");
        }
        return new AddedVO(saved.size());
    }

    public void removeParticipant(Long meetingId, Long participantId) {
        guard.writable(meetingId);
        participantRepository.deleteById(participantId);
        logWriter.append(meetingId, "移除参与人", "移除参与人 id=" + participantId);
    }

    private Agenda findAgenda(Long id) {
        return agendaRepository.findById(id)
                .orElseThrow(() -> new ServiceException("议题不存在或已被删除"));
    }

    private int nextSort(Long meetingId) {
        return agendaRepository.findByMeetingId(meetingId).size() + 1;
    }

    /** 按当前列表顺序重写 sort=1..n，消除删除后的空洞。 */
    private void resort(Long meetingId) {
        List<Agenda> agendas = new ArrayList<>(agendaRepository.findByMeetingId(meetingId));
        for (int i = 0; i < agendas.size(); i++) {
            agendas.get(i).setSort(i + 1);
        }
        agendaRepository.saveAll(agendas);
    }
}
