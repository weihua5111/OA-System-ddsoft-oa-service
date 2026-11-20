package org.flowengine.admin.application.meeting.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import org.flowengine.admin.application.meeting.dto.*;
import org.flowengine.admin.application.meeting.vo.*;

import java.util.List;

/**
 * 会议管理服务接口
 *
 * @author 陈伟华
 */
public interface IMeetingService {

    // ==================== 会议管理 ====================

    /**
     * 分页查询会议列表
     */
    IPage<MeetingVO> listPage(MeetingQueryDTO dto);

    /**
     * 获取会议详情
     */
    MeetingDetailVO getDetail(String id);

    /**
     * 保存会议
     */
    String saveMeeting(MeetingSaveDTO dto);

    /**
     * 删除会议
     */
    boolean deleteMeeting(String id);

    /**
     * 取消会议（状态置为已取消，不物理删除）
     */
    boolean cancelMeeting(String id);

    /**
     * 获取会议统计数据
     */
    List<MeetingStatisticsVO.StatusCount> getStatistics();

    // ==================== 会议参与人 ====================

    /**
     * 获取会议参与人列表
     */
    List<MeetingPersonVO> getMeetingPersonList(String meetingId);

    /**
     * 会议签到
     */
    boolean signIn(String meetingId);

    /**
     * 会议报名
     */
    boolean signup(MeetingSignupDTO dto);

    // ==================== 会议部门 ====================

    /**
     * 获取会议参与部门列表
     */
    List<MeetingDeptVO> getMeetingDeptList(String meetingId);

    /**
     * 获取会议部门人员列表
     */
    List<MeetingDeptPersonVO> getMeetingDeptPersonList(String meetingId);

    // ==================== 会议议程 ====================

    /**
     * 获取会议议程列表
     */
    List<MeetingAgendaVO> getMeetingAgendaList(String meetingId);

    /**
     * 删除会议议程
     */
    boolean deleteAgenda(String id);

    // ==================== 催办接口 ====================

    /**
     * 催办部门
     */
    boolean remindDept(MeetingRemindDTO dto);

    /**
     * 催办人员
     */
    boolean remindPerson(MeetingRemindDTO dto);

    // ==================== 会议分享 ====================

    /**
     * 分享会议
     */
    boolean shareMeeting(MeetingShareDTO dto);

    // ==================== 单位报名 ====================

    /**
     * 单位报名
     */
    boolean deptSignup(DeptSignupDTO dto);

    // ==================== 日志 ====================

    /**
     * 获取会议操作日志
     */
    IPage<MeetingLogVO> getMeetingLogList(MeetingLogQueryDTO dto);
}
