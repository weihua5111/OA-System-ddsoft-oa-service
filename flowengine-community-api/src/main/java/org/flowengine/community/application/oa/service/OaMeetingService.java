package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingPO;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingRoomPO;

import java.util.List;
import java.util.Map;

/**
 * OA会议服务接口（Application 层）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaMeetingService {

    // ==================== 会议查询 ====================

    IPage<OaMeetingPO> findMeetingPage(String keyword, String status, String roomId,
                                      String beginBeginDate, String endBeginDate,
                                      int pageNo, int pageSize);

    Object findMeetingDetail(String id);

    List<Map<String, Object>> findMeetingCount(String status);

    // ==================== 会议CRUD ====================

    String createMeeting(Map<String, Object> data, String userId);

    void updateMeeting(String id, Map<String, Object> data, String userId);

    void cancelMeeting(String id, String userId);

    void deleteMeeting(String id, String userId);

    // ==================== 会议签到 ====================

    void meetingSignin(String meetingId, String userId);

    // ==================== 会议报名 ====================

    void signupSingle(Map<String, Object> data, String userId);

    void signupDept(Map<String, Object> data, String userId);

    // ==================== 会议室CRUD ====================

    List<OaMeetingRoomPO> findMeetingRoomList(String name, String device,
                                             Integer capacity, String companyId);

    OaMeetingRoomPO findMeetingRoomDetail(String id);

    String createMeetingRoom(Map<String, Object> data, String userId);

    void updateMeetingRoom(String id, Map<String, Object> data, String userId);

    void deleteMeetingRoom(String id, String userId);

    List<Map<String, Object>> findMeetingRoomUsage(String roomId);

    List<Map<String, String>> getMeetingRoomTypeDict();

    // ==================== 会议参与人/部门 ====================

    List<Map<String, Object>> findMeetingPersonList(String meetingId);

    List<Map<String, Object>> findMeetingDeptList(String meetingId);

    List<Map<String, Object>> findMeetingDeptPersonList(String meetingId);

    // ==================== 会议议程 ====================

    List<Map<String, Object>> findMeetingAgendaList(String meetingId);

    // ==================== 会议日志 ====================

    List<Map<String, Object>> findMeetingLog(String tableId);

    // ==================== 会议分享/催办 ====================

    void shareMeeting(Map<String, Object> data, String userId);

    void callDept(Map<String, Object> data, String userId);

    void callUser(Map<String, Object> data, String userId);

    // ==================== 会议类型字典 ====================

    List<Map<String, String>> getMeetingTypeDict();
}
