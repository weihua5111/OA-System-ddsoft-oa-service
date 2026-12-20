package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.meeting.domain.model.meeting.entity.Agenda;

import java.util.List;
import java.util.Optional;

public interface AgendaRepository {

    Agenda save(Agenda agenda);

    Optional<Agenda> findById(Long id);

    List<Agenda> findByMeetingId(Long meetingId);

    void deleteById(Long id);

    /** 删除后重排序号，保持 1..n 连续。 */
    void saveAll(List<Agenda> agendas);
}
