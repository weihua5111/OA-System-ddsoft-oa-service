package org.flowengine.meeting.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.meeting.application.dto.AgendaSaveDTO;
import org.flowengine.meeting.application.dto.ParticipantAddDTO;
import org.flowengine.meeting.application.service.AgendaAppService;
import org.flowengine.meeting.application.vo.AddedVO;
import org.flowengine.meeting.application.vo.AgendaVO;
import org.springframework.web.bind.annotation.*;

/**
 * 议程与参与人接口：议题增删改排序、参与人批量添加与移除。
 */
@SaCheckLogin
@RestController("meetingAgendaController")
@RequestMapping("/api/meeting")
@RequiredArgsConstructor
public class AgendaController {

    private final AgendaAppService agendaAppService;

    @PostMapping("/agenda/save")
    public R<AgendaVO> save(@RequestBody AgendaSaveDTO dto) {
        return R.ok(agendaAppService.save(dto));
    }

    @DeleteMapping("/agenda/{id}")
    public R<Void> remove(@PathVariable Long id, @RequestParam Long meetingId) {
        agendaAppService.remove(id, meetingId);
        return R.ok();
    }

    @PostMapping("/{id}/participants")
    public R<AddedVO> addParticipants(@PathVariable Long id, @RequestBody ParticipantAddDTO dto) {
        // 路径id为会议id，覆盖body中的meetingId，防止路径与正文不一致时写到别的会议。
        return R.ok(agendaAppService.addParticipants(new ParticipantAddDTO(id, dto.list())));
    }

    @DeleteMapping("/{id}/participants/{pid}")
    public R<Void> removeParticipant(@PathVariable Long id, @PathVariable Long pid) {
        agendaAppService.removeParticipant(id, pid);
        return R.ok();
    }
}
