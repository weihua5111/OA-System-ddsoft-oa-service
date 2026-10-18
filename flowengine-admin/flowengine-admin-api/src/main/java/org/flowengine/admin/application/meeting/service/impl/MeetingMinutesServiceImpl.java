package org.flowengine.admin.application.meeting.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.meeting.dto.MinutesSaveDTO;
import org.flowengine.admin.application.meeting.service.IMeetingMinutesService;
import org.flowengine.admin.application.meeting.vo.MeetingMinutesVO;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingEntity;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingMinutesAgendaEntity;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingMinutesEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingMinutesAgendaRepository;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingMinutesAgendaMapper;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingMinutesMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 会议纪要服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeetingMinutesServiceImpl implements IMeetingMinutesService {

    private final OaMeetingMinutesMapper minutesMapper;
    private final OaMeetingMinutesAgendaRepository agendaRepository;
    private final SysUserMapper sysUserMapper;
    private final OaMeetingRepository meetingRepository;

    @Override
    public List<MeetingMinutesVO> getMeetingMinutesList(String meetingId) {
        List<OaMeetingMinutesEntity> minutesList = minutesMapper.selectByMeetingId(meetingId);

        List<MeetingMinutesVO> result = new ArrayList<>();
        for (OaMeetingMinutesEntity m : minutesList) {
            MeetingMinutesVO vo = new MeetingMinutesVO();
            vo.setId(m.getId());
            vo.setMeetingId(m.getMeetingId());
            vo.setTitle(m.getTitle());
            vo.setContent(m.getContent());
            vo.setMemo(m.getMemo());
            vo.setNoticeText(m.getNoticeText());
            vo.setNoticeType(m.getNoticeType());
            vo.setCreateTime(m.getCreateTime());

            if (StringUtils.hasText(m.getCreateBy())) {
                try {
                    Long createById = Long.parseLong(m.getCreateBy().replace("admin_", ""));
                    SysUserEntity user = sysUserMapper.selectById(createById);
                    if (user != null) {
                        vo.setCreateById(user.getUserId());
                        vo.setCreateByName(user.getUserName());
                    }
                } catch (NumberFormatException e) {
                    vo.setCreateByName(m.getCreateBy());
                }
            }

            // 获取议程详情
            List<OaMeetingMinutesAgendaEntity> agendas = agendaRepository.findByMinutesId(m.getId());

            List<MeetingMinutesVO.AgendaDetailVO> agendaDetailList = new ArrayList<>();
            for (OaMeetingMinutesAgendaEntity a : agendas) {
                MeetingMinutesVO.AgendaDetailVO agendaVO = new MeetingMinutesVO.AgendaDetailVO();
                agendaVO.setId(a.getId());
                agendaVO.setMinutesId(a.getMinutesId());
                agendaVO.setTitle(a.getTitle());
                agendaVO.setContent(a.getContent());
                agendaVO.setReportDeptId(a.getReportDeptId());
                agendaVO.setReportDeptName(a.getReportDeptName());
                agendaVO.setReportUserId(a.getReportUserId());
                agendaVO.setReportUserName(a.getReportUserName());
                agendaVO.setReportUserAvatar(a.getReportUserAvatar());
                agendaVO.setConclusion(a.getConclusion());
                agendaDetailList.add(agendaVO);
            }
            vo.setAgendaDetailsList(agendaDetailList);

            result.add(vo);
        }

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String saveMinutes(MinutesSaveDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        // 仅会议发起人/主持人/记录人可保存会议纪要
        OaMeetingEntity meeting = meetingRepository.findById(dto.getMeetingId())
                .orElseThrow(() -> new ServiceException("会议不存在"));
        boolean authorized = (meeting.getConvenor() != null && meeting.getConvenor().equals(userId))
                || (meeting.getHostUserId() != null && meeting.getHostUserId().equals(userId))
                || (meeting.getLogUserId() != null && meeting.getLogUserId().equals(userId));
        if (!authorized) {
            throw new ServiceException("无权保存该会议的纪要");
        }

        OaMeetingMinutesEntity minutes = new OaMeetingMinutesEntity();
        boolean isUpdate = StringUtils.hasText(dto.getId());

        if (isUpdate) {
            minutes = minutesMapper.selectById(dto.getId());
            if (minutes == null) {
                throw new ServiceException("会议纪要不存在的");
            }
        }

        minutes.setMeetingId(dto.getMeetingId());
        minutes.setTitle(dto.getTitle());
        minutes.setContent(dto.getContent());
        minutes.setMemo(dto.getMemo());
        minutes.setNoticeText(dto.getNoticeText());
        minutes.setNoticeType(dto.getNoticeType());
        minutes.setUpdateBy(user.getUserName());
        minutes.setUpdateTime(LocalDateTime.now());

        if (isUpdate) {
            minutesMapper.updateById(minutes);

            // 删除旧的议程
            agendaRepository.deleteByMinutesId(minutes.getId());
        } else {
            minutes.setCreateBy(user.getUserName());
            minutes.setCreateTime(LocalDateTime.now());
            minutes.setDelFlag("0");
            minutesMapper.insert(minutes);
        }

        // 保存议程详情
        if (dto.getAgendaList() != null && !dto.getAgendaList().isEmpty()) {
            for (MinutesSaveDTO.AgendaDetailDTO a : dto.getAgendaList()) {
                OaMeetingMinutesAgendaEntity agenda = new OaMeetingMinutesAgendaEntity();
                agenda.setMinutesId(minutes.getId());
                agenda.setTitle(a.getTitle());
                agenda.setContent(a.getContent());
                agenda.setConclusion(a.getConclusion());

                if (StringUtils.hasText(a.getReportDept())) {
                    try {
                        agenda.setReportDeptId(Long.parseLong(a.getReportDept().toString()));
                    } catch (NumberFormatException e) {
                        log.warn("Invalid report dept id: {}", a.getReportDept());
                    }
                }

                if (StringUtils.hasText(a.getReportUser())) {
                    try {
                        agenda.setReportUserId(Long.parseLong(a.getReportUser().toString()));
                    } catch (NumberFormatException e) {
                        log.warn("Invalid report user id: {}", a.getReportUser());
                    }
                }

                agenda.setCreateBy(user.getUserName());
                agenda.setCreateTime(LocalDateTime.now());
                agenda.setDelFlag("0");
                agendaRepository.save(agenda);
            }
        }

        return minutes.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteMinutes(String id) {
        OaMeetingMinutesEntity minutes = minutesMapper.selectById(id);
        if (minutes == null) {
            throw new ServiceException("会议纪要不存在的");
        }

        // 删除议程
        agendaRepository.deleteByMinutesId(id);

        // 删除纪要
        return minutesMapper.deleteById(id) > 0;
    }
}
