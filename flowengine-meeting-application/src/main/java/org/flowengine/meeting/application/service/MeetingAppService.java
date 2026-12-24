package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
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
import java.time.LocalDateTime;
import java.time.LocalTime;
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

    /**
     * AI 能力写入口：新建会议草稿并加入主持人参与人（能力处理器不得直写 mt_meeting / mt_participant）。
     *
     * <p>语义对齐原能力：标题必填不超过 200；日期/起止时间可空，起止都传时结束须晚于开始；
     * 类型为空默认 regular；主持人取传入姓名（空则退化为用户 id）；状态 draft、提醒 15 分钟、参与人 role=host。
     * 会议编号沿用领域口径 MT+yyyyMMdd+3 位序号（原能力为 MT+id，格式差异见交付报告）。
     */
    public Meeting createByCapability(String tenantId, String title, LocalDate useDate, LocalTime startTime,
                                      LocalTime endTime, String content, String type,
                                      Long hostUserId, String hostName) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "MeetingAppService.createByCapability");
        if (hostUserId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        String titleText = title == null ? "" : title.trim();
        if (titleText.isEmpty()) {
            throw new ServiceException("会议标题不能为空");
        }
        if (titleText.length() > 200) {
            throw new ServiceException("title 长度不能超过 200");
        }
        if (startTime != null && endTime != null && !endTime.isAfter(startTime)) {
            throw new ServiceException("endTime 必须晚于 startTime");
        }
        String contentText = content == null ? "" : content.trim();
        if (contentText.length() > 5000) {
            throw new ServiceException("content 长度不能超过 5000");
        }
        String typeText = type == null ? "" : type.trim();
        if (typeText.isEmpty()) {
            typeText = "regular";
        }
        if (typeText.length() > 50) {
            throw new ServiceException("type 长度不能超过 50");
        }
        String host = hostName == null || hostName.isBlank() ? String.valueOf(hostUserId) : hostName.trim();
        String operator = String.valueOf(hostUserId);
        LocalDateTime now = LocalDateTime.now();
        Meeting meeting = new Meeting();
        meeting.setCode(nextCode());
        meeting.setStatus(MeetingStateMachine.DRAFT);
        meeting.setTitle(titleText);
        meeting.setType(typeText);
        meeting.setUseDate(useDate);
        meeting.setStartTime(startTime);
        meeting.setEndTime(endTime);
        meeting.setHost(host);
        meeting.setContent(contentText);
        meeting.setNoticeChannels(List.of());
        meeting.setRemindMinutes(15);
        meeting.setDelFlag("0");
        meeting.setCreateBy(operator);
        meeting.setCreateTime(now);
        Meeting saved;
        try {
            saved = meetingRepository.save(meeting);
        } catch (DuplicateKeyException e) {
            throw new ServiceException("会议编号生成冲突，请稍后重试");
        }
        logWriter.append(saved.getId(), "创建会议", "创建会议：" + saved.getTitle());
        Participant hostParticipant = new Participant();
        hostParticipant.setMeetingId(saved.getId());
        hostParticipant.setName(host);
        hostParticipant.setRole("host");
        hostParticipant.setReply("pending");
        hostParticipant.setSignin(false);
        hostParticipant.setUserId(hostUserId);
        hostParticipant.setDelFlag("0");
        hostParticipant.setCreateBy(operator);
        hostParticipant.setCreateTime(now);
        participantRepository.save(hostParticipant);
        return saved;
    }

    /**
     * AI 能力写入口：由会议主持人或创建人取消会议（能力处理器不得直写 mt_meeting）。
     *
     * <p>权限口径对齐原能力（host = 当前用户名 或 create_by = 当前用户 id）；
     * 状态流转走领域状态机（仅 draft/published/ongoing 可取消，已完成/已归档会议拒绝取消）。
     */
    public Meeting cancelByHostOrCreator(String tenantId, Long meetingId, Long userId, String userName) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "MeetingAppService.cancelByHostOrCreator");
        if (meetingId == null) {
            throw new ServiceException("会议 id 不能为空");
        }
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new ServiceException("会议不存在或仅主持人/创建人可取消：" + meetingId));
        String name = userName == null || userName.isBlank() ? String.valueOf(userId) : userName.trim();
        boolean hostMatch = meeting.getHost() != null && meeting.getHost().equals(name);
        boolean creatorMatch = String.valueOf(userId).equals(meeting.getCreateBy());
        if (!hostMatch && !creatorMatch) {
            throw new ServiceException("会议不存在或仅主持人/创建人可取消：" + meetingId);
        }
        MeetingStateMachine.requireTransition(meeting.getStatus(), MeetingStateMachine.CANCELLED);
        meeting.setStatus(MeetingStateMachine.CANCELLED);
        meetingRepository.save(meeting);
        logWriter.append(meetingId, "取消会议", "取消会议：" + meeting.getTitle());
        return meeting;
    }

    /**
     * AI 能力写入口：当前用户提交会议参会回执（能力处理器不得直写 mt_participant）。
     *
     * <p>领域原将 reply 定为只读（前端无写入口），此方法承载 AI 能力的显式写语义：
     * 仅允许修改本人（user_id = 当前用户）在有效会议下的参与人回执。
     */
    public Participant replyByParticipant(String tenantId, Long meetingId, Long userId, String reply) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "MeetingAppService.replyByParticipant");
        if (meetingId == null) {
            throw new ServiceException("会议 id 不能为空");
        }
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        String replyText = reply == null ? "" : reply.trim();
        if (replyText.isEmpty()) {
            throw new ServiceException("reply 不能为空");
        }
        // mt_participant.reply 实库与迁移都是 VARCHAR(16)：
        // 按 32 放行会让 17~32 字符先过校验、再在数据库层报「value too long」并回滚整个事务，
        // 故这里与列宽对齐（回执语义本身也只是状态词，不需要自由文本）。
        if (replyText.length() > 16) {
            throw new ServiceException("reply 长度不能超过 16");
        }
        if (meetingRepository.findById(meetingId).isEmpty()) {
            throw new ServiceException("会议不存在或无权访问：" + meetingId);
        }
        Participant mine = participantRepository.findByMeetingId(meetingId).stream()
                .filter(item -> userId.equals(item.getUserId()))
                .findFirst()
                .orElse(null);
        if (mine == null) {
            throw new ServiceException("您不是该会议参与人，无法提交回执");
        }
        mine.setReply(replyText);
        mine.setUpdateBy(String.valueOf(userId));
        mine.setUpdateTime(LocalDateTime.now());
        return participantRepository.save(mine);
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
