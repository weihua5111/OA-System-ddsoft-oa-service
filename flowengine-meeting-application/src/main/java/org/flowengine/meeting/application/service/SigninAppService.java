package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.meeting.application.dto.SigninDTO;
import org.flowengine.meeting.application.vo.MeetingBriefVO;
import org.flowengine.meeting.application.vo.SigninCheckVO;
import org.flowengine.meeting.application.vo.SigninVO;
import org.flowengine.meeting.domain.model.meeting.entity.Meeting;
import org.flowengine.meeting.domain.model.meeting.entity.SignIn;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingRepository;
import org.flowengine.meeting.domain.model.meeting.repository.ParticipantRepository;
import org.flowengine.meeting.domain.model.meeting.repository.SignInRepository;
import org.flowengine.meeting.domain.service.MeetingStateMachine;
import org.flowengine.meeting.domain.service.SigninCodePolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * 签到应用服务。扫码页为匿名访客场景，签到码是唯一凭据，不依赖登录态。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class SigninAppService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final SignInRepository signInRepository;
    private final ParticipantRepository participantRepository;
    private final MeetingRepository meetingRepository;
    private final MeetingGuard guard;
    private final MeetingLogWriter logWriter;
    private final MeetingAssembler assembler;

    /** 扫码链接校验：会议存在 + 签到码匹配 + 状态允许签到。只读。 */
    public SigninCheckVO check(Long meetingId, String code) {
        SigninCheckVO vo = new SigninCheckVO();
        Optional<Meeting> found = meetingRepository.findById(meetingId);
        if (found.isEmpty()) {
            vo.setReason("会议不存在");
            return vo;
        }
        Meeting meeting = found.get();
        if (!SigninCodePolicy.of(String.valueOf(meeting.getId()), meeting.getCode()).equals(code)) {
            vo.setReason("签到码不正确");
            return vo;
        }
        String blocked = signinBlockedReason(meeting.getStatus());
        if (blocked != null) {
            vo.setReason(blocked);
            return vo;
        }
        vo.setValid(true);
        vo.setMeeting(brief(meeting));
        return vo;
    }

    /** 签到码派生，返回给已登录的管理端展示二维码。 */
    public String signinCode(Long id) {
        Meeting meeting = guard.find(id);
        return SigninCodePolicy.of(String.valueOf(meeting.getId()), meeting.getCode());
    }

    /**
     * 签到：门禁 → 签到码校验 → 同名去重 → 写记录 → 回写参与人 → 写日志。
     * 扫码落地页匿名放行，签到码是唯一凭据，故匿名请求无论扫码/手动都必须校验码；
     * 已登录的管理端内部签到（如模拟扫码）不重复要求码，避免无码的内部操作被拦。
     */
    public SigninVO signin(Long meetingId, SigninDTO dto) {
        Meeting meeting = guard.find(meetingId);
        MeetingStateMachine.requireSigninOpen(meeting.getStatus());
        boolean anonymous = !SecurityUtils.isLogin();
        if (anonymous && !SigninCodePolicy.of(String.valueOf(meeting.getId()), meeting.getCode()).equals(dto.code())) {
            throw new ServiceException("签到码不正确");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new ServiceException("签到人姓名不能为空");
        }
        if (signInRepository.findByMeetingIdAndName(meetingId, dto.name()).isPresent()) {
            throw new ServiceException("该人员已签到，请勿重复提交");
        }

        SignIn signIn = new SignIn();
        signIn.setMeetingId(meetingId);
        signIn.setName(dto.name());
        signIn.setDept(dto.dept());
        signIn.setSigninTime(LocalTime.now());
        signIn.setType(dto.type() == null ? "manual" : dto.type());
        SignIn saved = signInRepository.save(signIn);
        participantRepository.markSignin(meetingId, dto.name());
        logWriter.append(meetingId, "签到", dto.name() + " 完成签到（" + signIn.getType() + "）");
        return assembler.signin(saved);
    }

    public List<SigninVO> list(Long meetingId) {
        return signInRepository.findByMeetingId(meetingId).stream().map(assembler::signin).toList();
    }

    private String signinBlockedReason(String status) {
        return switch (status) {
            case MeetingStateMachine.DRAFT -> "会议尚未发布，暂不能签到";
            case MeetingStateMachine.CANCELLED -> "会议已取消，无法签到";
            case MeetingStateMachine.ARCHIVED -> "会议已归档，签到已关闭";
            default -> null;
        };
    }

    private MeetingBriefVO brief(Meeting meeting) {
        MeetingBriefVO vo = new MeetingBriefVO();
        vo.setId(meeting.getId());
        vo.setTitle(meeting.getTitle());
        vo.setDate(meeting.getUseDate() == null ? null : meeting.getUseDate().toString());
        vo.setStart(meeting.getStartTime() == null ? null : meeting.getStartTime().format(TIME));
        vo.setEnd(meeting.getEndTime() == null ? null : meeting.getEndTime().format(TIME));
        vo.setHost(meeting.getHost());
        vo.setStatus(meeting.getStatus());
        return vo;
    }
}
