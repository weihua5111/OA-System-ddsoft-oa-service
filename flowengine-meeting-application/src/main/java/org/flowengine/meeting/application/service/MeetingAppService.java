package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.application.dto.MeetingSaveDTO;
import org.flowengine.meeting.application.vo.AgendaVO;
import org.flowengine.meeting.application.vo.MeetingDetailVO;
import org.flowengine.meeting.application.vo.MeetingLogVO;
import org.flowengine.meeting.application.vo.MeetingVO;
import org.flowengine.meeting.application.vo.ParticipantVO;
import org.flowengine.meeting.application.vo.SigninVO;
import org.flowengine.meeting.application.vo.TaskVO;
import org.flowengine.meeting.domain.model.meeting.entity.Agenda;
import org.flowengine.meeting.domain.model.meeting.entity.Meeting;
import org.flowengine.meeting.domain.model.meeting.entity.Participant;
import org.flowengine.meeting.domain.model.meeting.entity.SignIn;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingLog;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingTask;
import org.flowengine.meeting.domain.model.meeting.entity.Minutes;
import org.flowengine.meeting.domain.model.meeting.query.MeetingQuery;
import org.flowengine.meeting.domain.model.meeting.repository.AgendaRepository;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingLogRepository;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingRepository;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingTaskRepository;
import org.flowengine.meeting.domain.model.meeting.repository.MinutesRepository;
import org.flowengine.meeting.domain.model.meeting.repository.ParticipantRepository;
import org.flowengine.meeting.domain.model.meeting.repository.ReservationRepository;
import org.flowengine.meeting.domain.model.meeting.repository.SignInRepository;
import org.flowengine.meeting.domain.service.MeetingStateMachine;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 会议主流程应用服务。生命周期状态流转集中在此，详情聚合按 meetingId 批量取子实体，禁 N+1。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class MeetingAppService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MeetingRepository meetingRepository;
    private final AgendaRepository agendaRepository;
    private final ParticipantRepository participantRepository;
    private final SignInRepository signInRepository;
    private final MeetingTaskRepository taskRepository;
    private final MinutesRepository minutesRepository;
    private final MeetingLogRepository logRepository;
    private final ReservationRepository reservationRepository;
    private final MeetingGuard guard;
    private final MeetingLogWriter logWriter;
    private final MeetingAssembler assembler;

    public PageResult<MeetingVO> list(int pageNum, int pageSize, MeetingQuery query) {
        int size = Math.min(pageSize, MAX_PAGE_SIZE);
        return mapPage(meetingRepository.selectPage(pageNum, size, query));
    }

    /** 详情聚合：主表 + 各子表按 meetingId 各一次查询，不逐条回查。 */
    public MeetingDetailVO detail(Long id) {
        Meeting meeting = guard.find(id);
        MeetingDetailVO vo = new MeetingDetailVO();
        copyBase(assembler.meeting(meeting), vo);

        List<Agenda> agendas = agendaRepository.findByMeetingId(id);
        List<Participant> participants = participantRepository.findByMeetingId(id);
        List<SignIn> signins = signInRepository.findByMeetingId(id);
        List<MeetingTask> tasks = taskRepository.findByMeetingId(id);
        List<MeetingLog> logs = logRepository.findByMeetingId(id);
        vo.setAgenda(agendas.stream().map(assembler::agenda).toList());
        vo.setParticipants(participants.stream().map(assembler::participant).toList());
        vo.setSignins(signins.stream().map(assembler::signin).toList());
        vo.setTasks(tasks.stream().map(assembler::task).toList());
        vo.setLogs(logs.stream().map(assembler::log).toList());

        minutesRepository.findByMeetingId(id).ifPresent(minutes -> {
            vo.setMinutes(minutes.getContent());
            vo.setMinutesFiles(minutes.getAttachments());
        });
        vo.setReservation(reservationRepository.findActiveByMeetingId(id).stream()
                .findFirst().map(assembler::reservation).orElse(null));
        return vo;
    }

    /** 新建写"创建会议"日志；更新受归档/取消只读守卫。 */
    public MeetingVO save(MeetingSaveDTO dto) {
        Meeting meeting;
        boolean created = dto.id() == null;
        if (created) {
            meeting = new Meeting();
            meeting.setCode(nextCode());
            meeting.setStatus(MeetingStateMachine.DRAFT);
        } else {
            meeting = guard.writable(dto.id());
        }
        meeting.setTitle(dto.title());
        meeting.setType(dto.type());
        meeting.setRoomId(dto.roomId());
        meeting.setUseDate(MeetingCodec.date(dto.date()));
        meeting.setStartTime(MeetingCodec.time(dto.start()));
        meeting.setEndTime(MeetingCodec.time(dto.end()));
        meeting.setDeadline(MeetingCodec.date(dto.deadline()));
        meeting.setHost(dto.host());
        meeting.setRecorder(dto.recorder());
        meeting.setContent(dto.content());
        meeting.setNoticeChannels(dto.noticeChannels() == null ? List.of() : dto.noticeChannels());
        meeting.setRemindMinutes(dto.remindMinutes() == null ? 15 : dto.remindMinutes());

        Meeting saved;
        if (created) {
            // nextCode 先查后写不保证原子，并发创建会撞 uk_mt_meeting_code 唯一索引，由 DB 兜底。
            // 约束违反后事务进入 aborted 状态，同一事务内再算编号或重试写入只会继续报错，
            // 因此转成业务异常让事务整体回滚，由客户端重试，不在 catch 内重试。
            try {
                saved = meetingRepository.save(meeting);
            } catch (DuplicateKeyException e) {
                throw new ServiceException("会议编号生成冲突，请稍后重试");
            }
        } else {
            // 更新分支沿用原编号，不产生该冲突。
            saved = meetingRepository.save(meeting);
        }
        if (created) {
            logWriter.append(saved.getId(), "创建会议", "创建会议：" + saved.getTitle());
        }
        return assembler.meeting(saved);
    }

    public void publish(Long id) {
        transition(id, MeetingStateMachine.PUBLISHED, "发布会议");
    }

    public void cancel(Long id) {
        transition(id, MeetingStateMachine.CANCELLED, "取消会议");
    }

    public void start(Long id) {
        transition(id, MeetingStateMachine.ONGOING, "开始会议");
    }

    public void finish(Long id) {
        transition(id, MeetingStateMachine.COMPLETED, "结束会议");
    }

    private void transition(Long id, String target, String action) {
        Meeting meeting = guard.writable(id);
        MeetingStateMachine.requireTransition(meeting.getStatus(), target);
        meeting.setStatus(target);
        meetingRepository.save(meeting);
        logWriter.append(id, action, action + "：" + meeting.getTitle());
    }

    public List<MeetingLogVO> log(Long id) {
        guard.find(id);
        return logRepository.findByMeetingId(id).stream().map(assembler::log).toList();
    }

    /** 当日编号递增：先取当日已有数量决定序号，唯一索引由 DB 兜底并发重号。 */
    private String nextCode() {
        LocalDate today = LocalDate.now();
        int seq = 1;
        String code;
        do {
            code = MeetingCodec.code(today, seq++);
        } while (meetingRepository.existsByCode(code));
        return code;
    }

    private void copyBase(MeetingVO src, MeetingDetailVO dst) {
        dst.setId(src.getId());
        dst.setCode(src.getCode());
        dst.setTitle(src.getTitle());
        dst.setType(src.getType());
        dst.setStatus(src.getStatus());
        dst.setRoomId(src.getRoomId());
        dst.setDate(src.getDate());
        dst.setStart(src.getStart());
        dst.setEnd(src.getEnd());
        dst.setDeadline(src.getDeadline());
        dst.setHost(src.getHost());
        dst.setRecorder(src.getRecorder());
        dst.setContent(src.getContent());
        dst.setNoticeChannels(src.getNoticeChannels());
        dst.setRemindMinutes(src.getRemindMinutes());
        dst.setSigninCode(src.getSigninCode());
        dst.setArchivedAt(src.getArchivedAt());
        dst.setCreatedAt(src.getCreatedAt());
    }

    private PageResult<MeetingVO> mapPage(PageResult<Meeting> page) {
        return PageResult.of(page.getRows().stream().map(assembler::meeting).toList(),
                page.getTotal(), page.getPageNum(), page.getPageSize());
    }
}
