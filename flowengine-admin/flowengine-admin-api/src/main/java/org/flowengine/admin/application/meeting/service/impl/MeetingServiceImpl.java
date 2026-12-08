package org.flowengine.admin.application.meeting.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.meeting.dto.*;
import org.flowengine.admin.application.meeting.service.IMeetingService;
import org.flowengine.admin.application.meeting.vo.*;
import org.flowengine.admin.domain.entity.SysDeptEntity;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.admin.domain.model.meeting.entity.*;
import org.flowengine.admin.domain.model.meeting.repository.*;
import org.flowengine.admin.infrastructure.mapper.SysDeptMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserMapper;
import org.flowengine.admin.infrastructure.meeting.mapper.*;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 会议管理服务实现类
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeetingServiceImpl implements IMeetingService {

    private final OaMeetingRepository meetingRepository;
    private final OaMeetingPersonMapper personMapper;
    private final OaMeetingDeptMapper deptMapper;
    private final OaMeetingDeptPersonRepository deptPersonRepository;
    private final OaMeetingAgendaMapper agendaMapper;
    private final OaMeetingLogRepository logRepository;
    private final OaMeetingRoomMapper roomMapper;
    private final SysUserMapper sysUserMapper;
    private final SysDeptMapper sysDeptMapper;
    private final ObjectMapper objectMapper;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public IPage<MeetingVO> listPage(MeetingQueryDTO dto) {
        Page<MeetingVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        IPage<MeetingVO> result = meetingRepository.selectMeetingPage(page, dto);

        for (MeetingVO vo : result.getRecords()) {
            if (!OaMeetingEntity.STATUS_CANCELLED.equals(vo.getStatus())) {
                vo.setStatus(calculateStatus(vo.getBeginDate(), vo.getEndDate()));
            }
            vo.setStatusText(getStatusText(vo.getStatus()));
        }

        return result;
    }

    @Override
    public MeetingDetailVO getDetail(String id) {
        OaMeetingEntity meeting = meetingRepository.findById(id)
                .orElseThrow(() -> new ServiceException("会议不存在"));

        MeetingDetailVO vo = new MeetingDetailVO();
        vo.setId(meeting.getId());
        vo.setTitle(meeting.getTitle());
        vo.setType(meeting.getType());
        vo.setStatus(meeting.getStatus());
        vo.setStatusText(getStatusText(meeting.getStatus()));
        vo.setBeginDate(meeting.getBeginDate());
        vo.setEndDate(meeting.getEndDate());
        vo.setDeadline(meeting.getDeadline());
        vo.setContent(meeting.getContent());
        vo.setNoticeText(meeting.getNoticeText());
        vo.setNoticeType(meeting.getNoticeType());
        vo.setNoticeBeforeMinutes(meeting.getNoticeBeforeMinutes());
        vo.setNoticeTimes(meeting.getNoticeTimes());
        vo.setNoticeTimeInterval(meeting.getNoticeTimeInterval());
        vo.setRoomId(meeting.getRoomId());
        vo.setHostUserId(meeting.getHostUserId());
        vo.setLogUserId(meeting.getLogUserId());
        vo.setConvenor(meeting.getConvenor());
        vo.setCreateTime(meeting.getCreateTime());

        if (meeting.getBeginDate() != null && meeting.getEndDate() != null) {
            long minutes = Duration.between(meeting.getBeginDate(), meeting.getEndDate()).toMinutes();
            vo.setDuration((int) minutes);
        }

        if (!OaMeetingEntity.STATUS_CANCELLED.equals(meeting.getStatus())) {
            vo.setStatus(calculateStatus(meeting.getBeginDate(), meeting.getEndDate()));
        }
        vo.setStatusText(getStatusText(vo.getStatus()));

        // 设置主持人信息
        if (meeting.getHostUserId() != null) {
            vo.setHostUser(buildUserVO(meeting.getHostUserId()));
        }

        // 设置记录人信息
        if (meeting.getLogUserId() != null) {
            vo.setLogUser(buildUserVO(meeting.getLogUserId()));
        }

        // 设置发起人信息
        if (meeting.getConvenor() != null) {
            vo.setPublisher(buildUserVO(meeting.getConvenor()));
        }

        // 设置会议室信息
        if (StringUtils.hasText(meeting.getRoomId())) {
            OaMeetingRoomEntity room = roomMapper.selectById(meeting.getRoomId());
            if (room != null) {
                MeetingDetailVO.MeetingRoomVO roomVO = new MeetingDetailVO.MeetingRoomVO();
                roomVO.setId(room.getId());
                roomVO.setName(room.getName());
                roomVO.setAddress(room.getAddress());
                roomVO.setCapacity(room.getCapacity());
                vo.setRoom(roomVO);
            }
        }

        // 获取参与人列表
        List<MeetingDetailVO.MeetingPersonVO> personVOList = new java.util.ArrayList<>();
        for (MeetingPersonVO p : getMeetingPersonList(id)) {
            MeetingDetailVO.MeetingPersonVO personVO = new MeetingDetailVO.MeetingPersonVO();
            personVO.setId(p.getId());
            personVO.setMeetingId(p.getMeetingId());
            personVO.setUserId(p.getUserId());
            personVO.setType(p.getType());
            personVO.setJoinFlag(p.getJoinFlag());
            personVO.setSignFlag(p.getSignFlag());
            personVO.setSignDate(p.getSignDate());
            personVO.setReadFlag(p.getReadFlag());
            personVO.setMemo(p.getMemo());
            personVO.setUser(buildUserVO(p.getUserId()));
            personVOList.add(personVO);
        }
        vo.setOaMeetingPersonList(personVOList);

        // 获取参与部门列表
        List<MeetingDetailVO.MeetingDeptVO> deptVOList = new java.util.ArrayList<>();
        for (MeetingDeptVO d : getMeetingDeptList(id)) {
            MeetingDetailVO.MeetingDeptVO deptItemVO = new MeetingDetailVO.MeetingDeptVO();
            deptItemVO.setId(d.getId());
            deptItemVO.setMeetingId(d.getMeetingId());
            deptItemVO.setDeptId(d.getDeptId());
            deptItemVO.setType(d.getType());
            deptItemVO.setJoinCount(d.getJoinCount());
            deptItemVO.setLeaveCount(d.getLeaveCount());
            deptItemVO.setReadFlag(d.getReadFlag());
            deptItemVO.setMemo(d.getMemo());
            deptItemVO.setDept(buildDeptVO(d.getDeptId()));
            deptVOList.add(deptItemVO);
        }
        vo.setOaMeetingDeptList(deptVOList);

        // 获取议程列表
        List<MeetingDetailVO.MeetingAgendaVO> agendaVOList = new java.util.ArrayList<>();
        for (MeetingAgendaVO a : getMeetingAgendaList(id)) {
            MeetingDetailVO.MeetingAgendaVO agendaItemVO = new MeetingDetailVO.MeetingAgendaVO();
            agendaItemVO.setId(a.getId());
            agendaItemVO.setMeetingId(a.getMeetingId());
            agendaItemVO.setSort(a.getSort());
            agendaItemVO.setTitle(a.getTitle());
            agendaItemVO.setContent(a.getContent());
            agendaItemVO.setConclusion(a.getConclusion());
            agendaItemVO.setReportDeptId(a.getReportDeptId());
            agendaItemVO.setReportUserId(a.getReportUserId());
            agendaItemVO.setReportDept(buildDeptVO(a.getReportDeptId()));
            agendaItemVO.setReportUser(buildUserVO(a.getReportUserId()));
            agendaVOList.add(agendaItemVO);
        }
        vo.setOaMeetingAgendaList(agendaVOList);

        return vo;
    }

    /**
     * 组装前端表格用的用户展示信息（展示名、部门名、联系方式一并下发，前端不必再回查）
     */
    private MeetingDetailVO.UserVO buildUserVO(Long userId) {
        if (userId == null) {
            return null;
        }
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            return null;
        }

        MeetingDetailVO.UserVO vo = new MeetingDetailVO.UserVO();
        vo.setUserId(user.getUserId());
        vo.setId(user.getUserId());
        vo.setUserName(user.getUserName());
        vo.setNickName(user.getNickName());
        vo.setAvatar(user.getAvatar());
        vo.setName(StringUtils.hasText(user.getNickName()) ? user.getNickName() : user.getUserName());
        vo.setMobile(user.getPhone() != null ? user.getPhone() : user.getPhonenumber());

        SysDeptEntity dept = user.getDeptId() != null ? sysDeptMapper.selectById(user.getDeptId()) : null;
        if (dept != null) {
            vo.setOfficeName(dept.getDeptName());
        }

        return vo;
    }

    /**
     * 组装部门展示信息
     */
    private MeetingDetailVO.DeptVO buildDeptVO(Long deptId) {
        if (deptId == null) {
            return null;
        }
        SysDeptEntity dept = sysDeptMapper.selectById(deptId);
        if (dept == null) {
            return null;
        }

        MeetingDetailVO.DeptVO vo = new MeetingDetailVO.DeptVO();
        vo.setId(dept.getDeptId());
        vo.setName(dept.getDeptName());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String saveMeeting(MeetingSaveDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        OaMeetingEntity meeting = new OaMeetingEntity();
        boolean isUpdate = StringUtils.hasText(dto.getId());

        if (isUpdate) {
            meeting = meetingRepository.findById(dto.getId())
                    .orElseThrow(() -> new ServiceException("会议不存在"));
        }

        meeting.setTitle(dto.getTitle());
        meeting.setType(dto.getType());
        meeting.setBeginDate(dto.getBeginDate());
        meeting.setEndDate(dto.getEndDate());
        meeting.setDeadline(dto.getDeadline());
        meeting.setRoomId(dto.getRoomId());
        meeting.setContent(dto.getContent());
        meeting.setNoticeText(dto.getNoticeText());
        meeting.setNoticeType(dto.getNoticeType());
        meeting.setNoticeBeforeMinutes(dto.getNoticeBeforeMinutes());
        meeting.setNoticeTimes(dto.getNoticeTimes());
        meeting.setNoticeTimeInterval(dto.getNoticeTimeInterval());

        // 设置主持人
        if (StringUtils.hasText(dto.getHostUser())) {
            meeting.setHostUserId(Long.parseLong(dto.getHostUser()));
        }

        // 设置记录人
        if (StringUtils.hasText(dto.getLogUser())) {
            meeting.setLogUserId(Long.parseLong(dto.getLogUser()));
        }

        // 设置发起人
        if (StringUtils.hasText(dto.getConvenor())) {
            meeting.setConvenor(Long.parseLong(dto.getConvenor()));
        }

        // 计算会议状态（已取消的会议不允许通过编辑“复活”）
        if (!(isUpdate && OaMeetingEntity.STATUS_CANCELLED.equals(meeting.getStatus()))) {
            meeting.setStatus(calculateStatus(dto.getBeginDate(), dto.getEndDate()));
        }

        meeting.setUpdateBy(user.getUserName());
        meeting.setUpdateTime(LocalDateTime.now());

        if (isUpdate) {
            meetingRepository.updateById(meeting);
        } else {
            meeting.setCreateBy(user.getUserName());
            meeting.setCreateTime(LocalDateTime.now());
            meeting.setDelFlag("0");
            meetingRepository.save(meeting);
        }

        String meetingId = meeting.getId();

        // 保存参与人
        if (dto.getOaMeetingPersonList() != null && !dto.getOaMeetingPersonList().isEmpty()) {
            if (isUpdate) {
                personMapper.deleteByMeetingId(meetingId);
            }
            for (MeetingSaveDTO.ParticipantDTO p : dto.getOaMeetingPersonList()) {
                OaMeetingPersonEntity person = new OaMeetingPersonEntity();
                person.setMeetingId(meetingId);
                person.setUserId(Long.parseLong(p.getUserId().toString()));
                person.setType(p.getType());
                person.setJoinFlag(OaMeetingPersonEntity.JOIN_FLAG_YES);
                person.setSignFlag(OaMeetingPersonEntity.SIGN_FLAG_NO);
                person.setCreateBy(user.getUserName());
                person.setCreateTime(LocalDateTime.now());
                person.setDelFlag("0");
                personMapper.insert(person);
            }
        }

        // 保存参与部门
        if (dto.getOaMeetingDeptList() != null && !dto.getOaMeetingDeptList().isEmpty()) {
            if (isUpdate) {
                deptMapper.deleteByMeetingId(meetingId);
            }
            for (MeetingSaveDTO.DeptDTO d : dto.getOaMeetingDeptList()) {
                OaMeetingDeptEntity dept = new OaMeetingDeptEntity();
                dept.setMeetingId(meetingId);
                dept.setDeptId(Long.parseLong(d.getDeptId().toString()));
                dept.setType(d.getType());
                dept.setCreateBy(user.getUserName());
                dept.setCreateTime(LocalDateTime.now());
                dept.setDelFlag("0");
                deptMapper.insert(dept);
            }
        }

        // 保存议程
        if (dto.getOaMeetingAgendaList() != null && !dto.getOaMeetingAgendaList().isEmpty()) {
            if (isUpdate) {
                agendaMapper.deleteByMeetingId(meetingId);
            }

            // 20261208-chenweihua：汇报部门/汇报人原先在议程循环内逐条 selectById，
            // 议程条数直接放大数据库往返。改为先按 id 批量预取再回填，查询次数与议程数解耦；
            // 只改查询方式，写入字段与顺序保持不变。
            Set<Long> reportDeptIds = new HashSet<>();
            Set<Long> reportUserIds = new HashSet<>();
            for (MeetingSaveDTO.AgendaDTO a : dto.getOaMeetingAgendaList()) {
                if (StringUtils.hasText(a.getReportDept())) {
                    try {
                        reportDeptIds.add(Long.parseLong(a.getReportDept()));
                    } catch (NumberFormatException ignore) {
                        // 历史非数字部门 ID：保持原样，不预取
                    }
                }
                if (StringUtils.hasText(a.getReportUser())) {
                    try {
                        reportUserIds.add(Long.parseLong(a.getReportUser()));
                    } catch (NumberFormatException ignore) {
                        // 历史非数字用户 ID：保持原样，不预取
                    }
                }
            }
            Map<Long, SysDeptEntity> deptMap = reportDeptIds.isEmpty() ? Map.of()
                    : sysDeptMapper.selectBatchIds(reportDeptIds).stream()
                            .collect(Collectors.toMap(SysDeptEntity::getDeptId, d -> d, (a, b) -> a));
            Map<Long, SysUserEntity> userMap = reportUserIds.isEmpty() ? Map.of()
                    : sysUserMapper.selectBatchIds(reportUserIds).stream()
                            .collect(Collectors.toMap(SysUserEntity::getUserId, u -> u, (a, b) -> a));

            for (MeetingSaveDTO.AgendaDTO a : dto.getOaMeetingAgendaList()) {
                OaMeetingAgendaEntity agenda = new OaMeetingAgendaEntity();
                agenda.setMeetingId(meetingId);
                agenda.setSort(a.getSort());
                agenda.setTitle(a.getTitle());
                agenda.setContent(a.getContent());
                agenda.setConclusion(a.getConclusion());

                if (StringUtils.hasText(a.getReportDept())) {
                    // 非数字 ID 维持原行为：parseLong 照常抛异常，不在批量化改造中吞掉
                    Long deptId = Long.parseLong(a.getReportDept());
                    agenda.setReportDeptId(deptId);
                    SysDeptEntity dept = deptMap.get(deptId);
                    if (dept != null) {
                        agenda.setReportDeptName(dept.getDeptName());
                    }
                }

                if (StringUtils.hasText(a.getReportUser())) {
                    Long userIdVal = Long.parseLong(a.getReportUser());
                    agenda.setReportUserId(userIdVal);
                    SysUserEntity reportUser = userMap.get(userIdVal);
                    if (reportUser != null) {
                        agenda.setReportUserName(reportUser.getUserName());
                        agenda.setReportUserAvatar(reportUser.getAvatar());
                    }
                }

                agenda.setCreateBy(user.getUserName());
                agenda.setCreateTime(LocalDateTime.now());
                agenda.setDelFlag("0");
                agendaMapper.insert(agenda);
            }
        }

        // 更新参与人数
        int userCount = personMapper.countByMeetingId(meetingId);
        meeting.setUserCount(userCount);
        meetingRepository.updateById(meeting);

        // 记录日志
        saveLog(meetingId, OaMeetingLogEntity.TABLE_MEETING,
                isUpdate ? OaMeetingLogEntity.OP_UPDATE : OaMeetingLogEntity.OP_CREATE,
                userId, user.getUserName(), "保存会议: " + meeting.getTitle());

        return meetingId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteMeeting(String id) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);

        OaMeetingEntity meeting = meetingRepository.findById(id)
                .orElseThrow(() -> new ServiceException("会议不存在"));

        checkMeetingManageAuth(meeting);

        // 删除参与人
        personMapper.deleteByMeetingId(id);

        // 删除部门
        deptMapper.deleteByMeetingId(id);

        // 删除议程
        agendaMapper.deleteByMeetingId(id);

        // 删除会议
        meetingRepository.deleteById(id);

        // 记录日志
        saveLog(id, OaMeetingLogEntity.TABLE_MEETING, OaMeetingLogEntity.OP_DELETE,
                userId, user != null ? user.getUserName() : "unknown", "删除会议: " + meeting.getTitle());

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelMeeting(String id) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);

        OaMeetingEntity meeting = meetingRepository.findById(id)
                .orElseThrow(() -> new ServiceException("会议不存在"));

        checkMeetingManageAuth(meeting);

        if (OaMeetingEntity.STATUS_CANCELLED.equals(meeting.getStatus())) {
            return true;
        }

        meeting.setStatus(OaMeetingEntity.STATUS_CANCELLED);
        meeting.setUpdateBy(user != null ? user.getUserName() : "unknown");
        meeting.setUpdateTime(LocalDateTime.now());
        meetingRepository.updateById(meeting);

        saveLog(id, OaMeetingLogEntity.TABLE_MEETING, OaMeetingLogEntity.OP_CANCEL,
                userId, user != null ? user.getUserName() : "unknown", "取消会议: " + meeting.getTitle());

        return true;
    }

    @Override
    public List<MeetingStatisticsVO.StatusCount> getStatistics() {
        List<MeetingStatisticsVO.StatusCount> statistics = meetingRepository.selectMeetingStatistics();

        int notStarted = 0, starting = 0, ongoing = 0, completed = 0;
        for (MeetingStatisticsVO.StatusCount stat : statistics) {
            switch (stat.getStatus()) {
                case OaMeetingEntity.STATUS_NOT_STARTED -> notStarted = stat.getCount();
                case OaMeetingEntity.STATUS_STARTING -> starting = stat.getCount();
                case OaMeetingEntity.STATUS_ONGOING -> ongoing = stat.getCount();
                case OaMeetingEntity.STATUS_COMPLETED -> completed = stat.getCount();
            }
        }

        if (statistics.isEmpty()) {
            statistics.add(createStatusCount(OaMeetingEntity.STATUS_NOT_STARTED, "未开始", notStarted));
            statistics.add(createStatusCount(OaMeetingEntity.STATUS_STARTING, "即将开始", starting));
            statistics.add(createStatusCount(OaMeetingEntity.STATUS_ONGOING, "进行中", ongoing));
            statistics.add(createStatusCount(OaMeetingEntity.STATUS_COMPLETED, "已完成", completed));
        }

        return statistics;
    }

    @Override
    public List<MeetingPersonVO> getMeetingPersonList(String meetingId) {
        List<OaMeetingPersonEntity> persons = personMapper.selectList(
            new LambdaQueryWrapper<OaMeetingPersonEntity>()
                .eq(OaMeetingPersonEntity::getMeetingId, meetingId)
        );

        List<MeetingPersonVO> result = new ArrayList<>();
        for (OaMeetingPersonEntity p : persons) {
            MeetingPersonVO vo = new MeetingPersonVO();
            vo.setId(p.getId());
            vo.setMeetingId(p.getMeetingId());
            vo.setUserId(p.getUserId());
            vo.setUserName(p.getUserName());
            vo.setUserAvatar(p.getUserAvatar());
            vo.setNickName(p.getUserName());
            vo.setType(p.getType());
            vo.setJoinFlag(p.getJoinFlag());
            vo.setSignFlag(p.getSignFlag());
            vo.setSignDate(p.getSignDate());
            vo.setReadFlag(p.getReadFlag());
            vo.setMemo(p.getMemo());
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean signIn(String meetingId) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        OaMeetingEntity meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new ServiceException("会议不存在"));

        OaMeetingPersonEntity person = personMapper.selectOne(
            new LambdaQueryWrapper<OaMeetingPersonEntity>()
                .eq(OaMeetingPersonEntity::getMeetingId, meetingId)
                .eq(OaMeetingPersonEntity::getUserId, userId)
        );

        if (person == null) {
            person = new OaMeetingPersonEntity();
            person.setMeetingId(meetingId);
            person.setUserId(userId);
            person.setUserName(user.getUserName());
            person.setUserAvatar(user.getAvatar());
            person.setType(OaMeetingPersonEntity.TYPE_PARTICIPATE);
            person.setJoinFlag(OaMeetingPersonEntity.JOIN_FLAG_YES);
            person.setCreateBy(user.getUserName());
            person.setCreateTime(LocalDateTime.now());
            person.setDelFlag("0");
            personMapper.insert(person);
        } else {
            person.setSignFlag(OaMeetingPersonEntity.SIGN_FLAG_YES);
            person.setSignDate(LocalDateTime.now());
            person.setUpdateBy(user.getUserName());
            person.setUpdateTime(LocalDateTime.now());
            personMapper.updateById(person);
        }

        // 记录日志
        saveLog(meetingId, OaMeetingLogEntity.TABLE_MEETING, OaMeetingLogEntity.OP_SIGN_IN,
                userId, user.getUserName(), "用户签到");

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean signup(MeetingSignupDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        OaMeetingEntity meeting = meetingRepository.findById(dto.getMeetingId())
                .orElseThrow(() -> new ServiceException("会议不存在"));

        OaMeetingPersonEntity person = personMapper.selectOne(
            new LambdaQueryWrapper<OaMeetingPersonEntity>()
                .eq(OaMeetingPersonEntity::getMeetingId, dto.getMeetingId())
                .eq(OaMeetingPersonEntity::getUserId, userId)
        );

        if (person == null) {
            person = new OaMeetingPersonEntity();
            person.setMeetingId(dto.getMeetingId());
            person.setUserId(userId);
            person.setUserName(user.getUserName());
            person.setUserAvatar(user.getAvatar());
            person.setJoinFlag(dto.getJoinFlag());
            person.setMemo(dto.getMemo());
            person.setCreateBy(user.getUserName());
            person.setCreateTime(LocalDateTime.now());
            person.setDelFlag("0");
            personMapper.insert(person);
        } else {
            person.setJoinFlag(dto.getJoinFlag());
            if (StringUtils.hasText(dto.getMemo())) {
                person.setMemo(dto.getMemo());
            }
            person.setUpdateBy(user.getUserName());
            person.setUpdateTime(LocalDateTime.now());
            personMapper.updateById(person);
        }

        // 记录日志
        saveLog(dto.getMeetingId(), OaMeetingLogEntity.TABLE_MEETING, OaMeetingLogEntity.OP_SIGNUP,
                userId, user.getUserName(), "用户报名: " + dto.getJoinFlag());

        return true;
    }

    @Override
    public List<MeetingDeptVO> getMeetingDeptList(String meetingId) {
        List<OaMeetingDeptEntity> depts = deptMapper.selectList(
            new LambdaQueryWrapper<OaMeetingDeptEntity>()
                .eq(OaMeetingDeptEntity::getMeetingId, meetingId)
        );

        List<MeetingDeptVO> result = new ArrayList<>();
        for (OaMeetingDeptEntity d : depts) {
            MeetingDeptVO vo = new MeetingDeptVO();
            vo.setId(d.getId());
            vo.setMeetingId(d.getMeetingId());
            vo.setDeptId(d.getDeptId());
            vo.setDeptName(d.getDeptName());
            vo.setType(d.getType());
            vo.setJoinCount(d.getJoinCount());
            vo.setLeaveCount(d.getLeaveCount());
            vo.setReadFlag(d.getReadFlag());
            vo.setMemo(d.getMemo());
            result.add(vo);
        }
        return result;
    }

    @Override
    public List<MeetingDeptPersonVO> getMeetingDeptPersonList(String meetingId) {
        List<OaMeetingDeptPersonEntity> persons = deptPersonRepository.findByMeetingId(meetingId);

        List<MeetingDeptPersonVO> result = new ArrayList<>();
        for (OaMeetingDeptPersonEntity p : persons) {
            MeetingDeptPersonVO vo = new MeetingDeptPersonVO();
            vo.setId(p.getId());
            vo.setMeetingId(p.getMeetingId());
            vo.setDeptId(p.getDeptId());
            vo.setDeptName(p.getDeptName());
            vo.setUserId(p.getUserId());
            vo.setUserName(p.getUserName());
            vo.setUserAvatar(p.getUserAvatar());
            vo.setType(p.getType());
            vo.setSignFlag(p.getSignFlag());
            result.add(vo);
        }
        return result;
    }

    @Override
    public List<MeetingAgendaVO> getMeetingAgendaList(String meetingId) {
        List<OaMeetingAgendaEntity> agendas = agendaMapper.selectList(
            new LambdaQueryWrapper<OaMeetingAgendaEntity>()
                .eq(OaMeetingAgendaEntity::getMeetingId, meetingId)
        );

        List<MeetingAgendaVO> result = new ArrayList<>();
        for (OaMeetingAgendaEntity a : agendas) {
            MeetingAgendaVO vo = new MeetingAgendaVO();
            vo.setId(a.getId());
            vo.setMeetingId(a.getMeetingId());
            vo.setSort(a.getSort());
            vo.setTitle(a.getTitle());
            vo.setContent(a.getContent());
            vo.setConclusion(a.getConclusion());
            vo.setReportDeptId(a.getReportDeptId());
            vo.setReportDeptName(a.getReportDeptName());
            vo.setReportUserId(a.getReportUserId());
            vo.setReportUserName(a.getReportUserName());
            vo.setReportUserAvatar(a.getReportUserAvatar());
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAgenda(String id) {
        OaMeetingAgendaEntity agenda = agendaMapper.selectById(id);
        if (agenda == null) {
            throw new ServiceException("议程不存在");
        }
        OaMeetingEntity meeting = meetingRepository.findById(agenda.getMeetingId())
                .orElseThrow(() -> new ServiceException("会议不存在"));
        checkMeetingManageAuth(meeting);
        return agendaMapper.deleteById(id) > 0;
    }

    /**
     * 校验当前用户是否为会议发起人/主持人/记录人（仅这些角色可删除会议或议程）。
     */
    private void checkMeetingManageAuth(OaMeetingEntity meeting) {
        Long userId = StpUtil.getLoginIdAsLong();
        boolean authorized = (meeting.getConvenor() != null && meeting.getConvenor().equals(userId))
                || (meeting.getHostUserId() != null && meeting.getHostUserId().equals(userId))
                || (meeting.getLogUserId() != null && meeting.getLogUserId().equals(userId));
        if (!authorized) {
            throw new ServiceException("无权操作该会议");
        }
    }

    @Override
    public boolean remindDept(MeetingRemindDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);

        OaMeetingEntity meeting = meetingRepository.findById(dto.getMeetingId())
                .orElseThrow(() -> new ServiceException("会议不存在"));

        // 当前未接入站内消息/IM 通知通道，无法真实送达催办通知。
        // 保留操作日志留痕，并显式失败避免假成功。
        saveLog(dto.getMeetingId(), OaMeetingLogEntity.TABLE_MEETING, OaMeetingLogEntity.OP_REMIND,
                userId, user != null ? user.getUserName() : "unknown",
                "催办部门: " + dto.getDeptIds());

        log.warn("[会议] 部门催办通知未送达，未接入消息通知通道, meetingId={}, userId={}", dto.getMeetingId(), userId);
        throw new ServiceException("会议催办通知暂未接入消息通道，功能未开通");
    }

    @Override
    public boolean remindPerson(MeetingRemindDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);

        OaMeetingEntity meeting = meetingRepository.findById(dto.getMeetingId())
                .orElseThrow(() -> new ServiceException("会议不存在"));

        // 当前未接入站内消息/IM 通知通道，无法真实送达催办通知。
        // 保留操作日志留痕，并显式失败避免假成功。
        saveLog(dto.getMeetingId(), OaMeetingLogEntity.TABLE_MEETING, OaMeetingLogEntity.OP_REMIND,
                userId, user != null ? user.getUserName() : "unknown",
                "催办人员: " + dto.getUserIds());

        log.warn("[会议] 人员催办通知未送达，未接入消息通知通道, meetingId={}, userId={}", dto.getMeetingId(), userId);
        throw new ServiceException("会议催办通知暂未接入消息通道，功能未开通");
    }

    @Override
    public boolean shareMeeting(MeetingShareDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);

        OaMeetingEntity meeting = meetingRepository.findById(dto.getMeetingId())
                .orElseThrow(() -> new ServiceException("会议不存在"));

        // 当前未实现会议分享（无分享目标持久化/链接生成能力）。
        // 保留操作日志留痕，并显式失败避免假成功。
        saveLog(dto.getMeetingId(), OaMeetingLogEntity.TABLE_MEETING, OaMeetingLogEntity.OP_SHARE,
                userId, user != null ? user.getUserName() : "unknown",
                "分享会议给: " + dto.getUserIds());

        log.warn("[会议] 会议分享未实现, meetingId={}, userId={}", dto.getMeetingId(), userId);
        throw new ServiceException("会议分享功能尚未实现");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deptSignup(DeptSignupDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        OaMeetingEntity meeting = meetingRepository.findById(dto.getMeetingId())
                .orElseThrow(() -> new ServiceException("会议不存在"));

        if (OaMeetingEntity.STATUS_CANCELLED.equals(meeting.getStatus())) {
            throw new ServiceException("会议已取消，不能报名");
        }

        SysDeptEntity dept = sysDeptMapper.selectById(dto.getDeptId());
        if (dept == null) {
            throw new ServiceException("部门不存在");
        }

        if (dto.getUserIds() == null || dto.getUserIds().isEmpty()) {
            throw new ServiceException("请选择报名人员");
        }

        // 已存在的单位报名人员，避免重复插入
        Set<Long> signedUserIds = deptPersonRepository.findByMeetingId(dto.getMeetingId()).stream()
                .map(OaMeetingDeptPersonEntity::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        int added = 0;
        for (Long targetUserId : dto.getUserIds()) {
            if (targetUserId == null || signedUserIds.contains(targetUserId)) {
                continue;
            }
            SysUserEntity target = sysUserMapper.selectById(targetUserId);
            if (target == null) {
                continue;
            }

            OaMeetingDeptPersonEntity deptPerson = new OaMeetingDeptPersonEntity();
            deptPerson.setMeetingId(dto.getMeetingId());
            deptPerson.setDeptId(dto.getDeptId());
            deptPerson.setDeptName(dept.getDeptName());
            deptPerson.setUserId(targetUserId);
            deptPerson.setUserName(target.getUserName());
            deptPerson.setUserAvatar(target.getAvatar());
            deptPerson.setType(OaMeetingDeptPersonEntity.TYPE_PARTICIPATE);
            deptPerson.setSignFlag(Integer.valueOf(OaMeetingDeptPersonEntity.SIGN_FLAG_NO));
            deptPerson.setCreateBy(user.getUserName());
            deptPerson.setCreateTime(LocalDateTime.now());
            deptPerson.setDelFlag("0");
            deptPersonRepository.save(deptPerson);

            // 同步进入参会人名单（已存在则跳过）
            OaMeetingPersonEntity person = personMapper.selectOne(
                    new LambdaQueryWrapper<OaMeetingPersonEntity>()
                            .eq(OaMeetingPersonEntity::getMeetingId, dto.getMeetingId())
                            .eq(OaMeetingPersonEntity::getUserId, targetUserId)
            );
            if (person == null) {
                person = new OaMeetingPersonEntity();
                person.setMeetingId(dto.getMeetingId());
                person.setUserId(targetUserId);
                person.setUserName(target.getUserName());
                person.setUserAvatar(target.getAvatar());
                person.setType(OaMeetingPersonEntity.TYPE_PARTICIPATE);
                person.setJoinFlag(OaMeetingPersonEntity.JOIN_FLAG_YES);
                person.setMemo(dto.getMemo());
                person.setCreateBy(user.getUserName());
                person.setCreateTime(LocalDateTime.now());
                person.setDelFlag("0");
                personMapper.insert(person);
            }
            added++;
        }

        // 更新参与人数
        meeting.setUserCount(personMapper.countByMeetingId(dto.getMeetingId()));
        meeting.setUpdateBy(user.getUserName());
        meeting.setUpdateTime(LocalDateTime.now());
        meetingRepository.updateById(meeting);

        // 记录日志
        saveLog(dto.getMeetingId(), OaMeetingLogEntity.TABLE_MEETING, OaMeetingLogEntity.OP_SIGNUP,
                userId, user.getUserName(),
                "单位报名: " + dept.getDeptName() + "，新增 " + added + " 人");

        return true;
    }

    @Override
    public IPage<MeetingLogVO> getMeetingLogList(MeetingLogQueryDTO dto) {
        Page<MeetingLogVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        return logRepository.selectMeetingLogPage(page, dto.getTableId());
    }

    // ==================== 私有方法 ====================

    private String calculateStatus(LocalDateTime beginDate, LocalDateTime endDate) {
        if (beginDate == null) {
            return OaMeetingEntity.STATUS_NOT_STARTED;
        }

        LocalDateTime now = LocalDateTime.now();

        if (now.isAfter(endDate)) {
            return OaMeetingEntity.STATUS_COMPLETED;
        }

        if (now.isBefore(beginDate)) {
            if (beginDate.isBefore(now.plusMinutes(30))) {
                return OaMeetingEntity.STATUS_STARTING;
            }
            return OaMeetingEntity.STATUS_NOT_STARTED;
        }

        return OaMeetingEntity.STATUS_ONGOING;
    }

    private String getStatusText(String status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case OaMeetingEntity.STATUS_NOT_STARTED -> "未开始";
            case OaMeetingEntity.STATUS_STARTING -> "即将开始";
            case OaMeetingEntity.STATUS_ONGOING -> "进行中";
            case OaMeetingEntity.STATUS_COMPLETED -> "已完成";
            case OaMeetingEntity.STATUS_CANCELLED -> OaMeetingEntity.STATUS_CANCELLED_TEXT;
            default -> "未知";
        };
    }

    private MeetingStatisticsVO.StatusCount createStatusCount(String status, String statusName, int count) {
        MeetingStatisticsVO.StatusCount stat = new MeetingStatisticsVO.StatusCount();
        stat.setStatus(status);
        stat.setStatusName(statusName);
        stat.setCount(count);
        return stat;
    }

    private void saveLog(String tableId, String tableName, String operationType, Long userId, String userName, String memo) {
        OaMeetingLogEntity log = new OaMeetingLogEntity();
        log.setTableId(tableId);
        log.setTableName(tableName);
        log.setOperationType(operationType);
        log.setUserId(userId);
        log.setUserName(userName);
        log.setMemo(memo);
        log.setCreateTime(LocalDateTime.now());
        logRepository.save(log);
    }
}
