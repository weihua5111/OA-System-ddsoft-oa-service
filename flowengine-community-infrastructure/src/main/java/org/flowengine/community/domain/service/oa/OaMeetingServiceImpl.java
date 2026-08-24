package org.flowengine.community.domain.service.oa;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.infrastructure.oa.mapper.OaMeetingMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingPO;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingRoomPO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * OA会议服务实现（Infrastructure Domain Service）
 * <p>
 * 委托给原有 OaMeetingService 实现，保持原有业务逻辑不变，
 * 仅将接口定义在 Domain 层，实现仍在 Infrastructure 层。
 * 缓存操作通过 Infrastructure 层已有的 OaCacheService 完成。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaMeetingServiceImpl implements OaMeetingService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaMeetingServiceImpl.class);

    private final OaMeetingMapper meetingMapper;
    private final OaCacheService cacheService;

    // ==================== 会议查询 ====================

    @Override
    @SuppressWarnings("unchecked")
    public com.baomidou.mybatisplus.core.metadata.IPage<Object> findMeetingPage(
            String keyword, String status, String roomId,
            String beginBeginDate, String endBeginDate,
            int pageNo, int pageSize) {
        String cacheKey = String.format("meeting:list:%s:%s:%s:%s:%s:%d:%d",
                keyword, status, roomId, beginBeginDate, endBeginDate, pageNo, pageSize);

        var cached = cacheService.getMeetingListFromL1(cacheKey);
        if (cached != null) {
            return (com.baomidou.mybatisplus.core.metadata.IPage<Object>) cached;
        }

        long start = System.currentTimeMillis();
        var page = meetingMapper.selectMeetingPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize),
                keyword, status, roomId, beginBeginDate, endBeginDate);
        log.info("Meeting list query, keyword={}, status={}, cost={}ms",
                keyword, status, System.currentTimeMillis() - start);

        cacheService.setMeetingListToL1(cacheKey, page);
        return (com.baomidou.mybatisplus.core.metadata.IPage<Object>) (com.baomidou.mybatisplus.core.metadata.IPage<?>) page;
    }

    @Override
    public Object findMeetingDetail(String id) {
        var cached = cacheService.getMeetingDetailFromL1(id);
        if (cached != null) {
            return cached;
        }

        OaMeetingPO meeting = meetingMapper.selectMeetingDetailById(id);
        if (meeting != null) {
            Map<String, Object> detail = new HashMap<>();
            detail.put("meeting", meeting);
            detail.put("participantList", meetingMapper.selectMeetingPersonList(id));
            detail.put("deptList", meetingMapper.selectMeetingDeptList(id));
            detail.put("agendaList", meetingMapper.selectMeetingAgendaList(id));

            cacheService.setMeetingDetailToL1(id, detail);
            return detail;
        }
        return meeting;
    }

    @Override
    public List<Map<String, Object>> findMeetingCount(String status) {
        return meetingMapper.selectMeetingCount(status);
    }

    // ==================== 会议CRUD ====================

    @Override
    public String createMeeting(Map<String, Object> data, String userId) {
        OaMeetingPO meeting = new OaMeetingPO();
        meeting.setMeetingTitle((String) data.get("title"));
        meeting.setContent((String) data.get("content"));
        meeting.setMeetingRoomId((String) data.get("roomId"));

        String startTimeStr = (String) data.get("startTime");
        String endTimeStr = (String) data.get("endTime");
        if (startTimeStr != null) {
            meeting.setBeginTime(LocalDateTime.parse(startTimeStr));
        }
        if (endTimeStr != null) {
            meeting.setEndTime(LocalDateTime.parse(endTimeStr));
        }

        meeting.setHostId((String) data.get("hostUserId"));
        meeting.setHostName((String) data.get("hostUserName"));
        meeting.setStatus("scheduled");
        meeting.setCreateTime(LocalDateTime.now());
        meeting.setCreateBy(userId);
        meeting.setDelFlag("0");

        meetingMapper.insert(meeting);
        cacheService.evictMeetingListCache();

        return String.valueOf(meeting.getId());
    }

    @Override
    public void updateMeeting(String id, Map<String, Object> data, String userId) {
        OaMeetingPO meeting = new OaMeetingPO();
        meeting.setId(Long.parseLong(id));

        if (data.containsKey("title")) meeting.setMeetingTitle((String) data.get("title"));
        if (data.containsKey("content")) meeting.setContent((String) data.get("content"));
        if (data.containsKey("roomId")) meeting.setMeetingRoomId((String) data.get("roomId"));
        if (data.containsKey("startTime")) {
            meeting.setBeginTime(LocalDateTime.parse((String) data.get("startTime")));
        }
        if (data.containsKey("endTime")) {
            meeting.setEndTime(LocalDateTime.parse((String) data.get("endTime")));
        }
        if (data.containsKey("status")) meeting.setStatus((String) data.get("status"));

        meeting.setUpdateTime(LocalDateTime.now());
        meeting.setUpdateBy(userId);

        meetingMapper.updateById(meeting);
        cacheService.evictMeetingDetailCache(id);
        cacheService.evictMeetingListCache();
    }

    @Override
    public void cancelMeeting(String id, String userId) {
        meetingMapper.updateMeetingStatus(id, "cancelled");
        cacheService.evictMeetingDetailCache(id);
        cacheService.evictMeetingListCache();
    }

    @Override
    public void deleteMeeting(String id, String userId) {
        meetingMapper.deleteById(id);
        cacheService.evictMeetingDetailCache(id);
        cacheService.evictMeetingListCache();
    }

    // ==================== 会议签到 ====================

    @Override
    public void meetingSignin(String meetingId, String userId) {
        meetingMapper.insertMeetingSignin(meetingId, userId, LocalDateTime.now());
        cacheService.evictMeetingDetailCache(meetingId);
    }

    // ==================== 会议报名 ====================

    @Override
    public void signupSingle(Map<String, Object> data, String userId) {
        String meetingId = (String) data.get("meetingId");
        String memo = (String) data.get("memo");
        String joinFlag = (String) data.getOrDefault("joinFlag", "1");

        meetingMapper.upsertMeetingPerson(meetingId, userId, "1", joinFlag, memo);
        cacheService.evictMeetingDetailCache(meetingId);
    }

    @Override
    public void signupDept(Map<String, Object> data, String userId) {
        String meetingId = (String) data.get("meetingId");
        String deptId = (String) data.get("deptId");
        String memo = (String) data.get("memo");

        meetingMapper.upsertMeetingDept(meetingId, deptId, memo);

        @SuppressWarnings("unchecked")
        List<Map<String, String>> personList = (List<Map<String, String>>) data.get("oaMeetingDeptPersonList");
        if (personList != null) {
            for (Map<String, String> person : personList) {
                meetingMapper.upsertMeetingPerson(meetingId, person.get("userId"), "2", "1", memo);
            }
        }

        cacheService.evictMeetingDetailCache(meetingId);
    }

    // ==================== 会议室CRUD ====================

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findMeetingRoomList(String name, String device,
                                                    Integer capacity, String companyId) {
        return (List<Object>) (List<?>) meetingMapper.selectMeetingRoomList(name, device, capacity, companyId);
    }

    @Override
    public Object findMeetingRoomDetail(String id) {
        return meetingMapper.selectMeetingRoomById(id);
    }

    @Override
    public String createMeetingRoom(Map<String, Object> data, String userId) {
        OaMeetingRoomPO room = new OaMeetingRoomPO();
        room.setRoomName((String) data.get("name"));
        room.setLocation((String) data.get("address"));
        room.setCapacity((Integer) data.get("capacity"));
        room.setEquipment((String) data.get("device"));
        room.setStatus((String) data.get("status"));
        room.setCreateTime(LocalDateTime.now());
        room.setCreateBy(userId);
        room.setDelFlag("0");

        meetingMapper.insertMeetingRoom(room);
        return String.valueOf(room.getId());
    }

    @Override
    public void updateMeetingRoom(String id, Map<String, Object> data, String userId) {
        OaMeetingRoomPO room = new OaMeetingRoomPO();
        room.setId(Long.parseLong(id));

        if (data.containsKey("name")) room.setRoomName((String) data.get("name"));
        if (data.containsKey("address")) room.setLocation((String) data.get("address"));
        if (data.containsKey("capacity")) room.setCapacity((Integer) data.get("capacity"));
        if (data.containsKey("device")) room.setEquipment((String) data.get("device"));
        if (data.containsKey("status")) room.setStatus((String) data.get("status"));

        room.setUpdateTime(LocalDateTime.now());
        room.setUpdateBy(userId);

        meetingMapper.updateMeetingRoom(room);
    }

    @Override
    public void deleteMeetingRoom(String id, String userId) {
        meetingMapper.deleteMeetingRoom(id);
    }

    @Override
    public List<Map<String, Object>> findMeetingRoomUsage(String roomId) {
        return meetingMapper.selectMeetingRoomUsage(roomId);
    }

    @Override
    public List<Map<String, String>> getMeetingRoomTypeDict() {
        return Arrays.asList(
                Map.of("label", "小型会议室", "value", "1"),
                Map.of("label", "中型会议室", "value", "2"),
                Map.of("label", "大型会议室", "value", "3"),
                Map.of("label", "视频会议室", "value", "4")
        );
    }

    // ==================== 会议参与人/部门 ====================

    @Override
    public List<Map<String, Object>> findMeetingPersonList(String meetingId) {
        return meetingMapper.selectMeetingPersonList(meetingId);
    }

    @Override
    public List<Map<String, Object>> findMeetingDeptList(String meetingId) {
        return meetingMapper.selectMeetingDeptList(meetingId);
    }

    @Override
    public List<Map<String, Object>> findMeetingDeptPersonList(String meetingId) {
        return meetingMapper.selectMeetingDeptPersonList(meetingId);
    }

    // ==================== 会议议程 ====================

    @Override
    public List<Map<String, Object>> findMeetingAgendaList(String meetingId) {
        return meetingMapper.selectMeetingAgendaList(meetingId);
    }

    // ==================== 会议日志 ====================

    @Override
    public List<Map<String, Object>> findMeetingLog(String tableId) {
        return meetingMapper.selectMeetingLog(tableId);
    }

    // ==================== 会议分享/催办 ====================

    @Override
    public void shareMeeting(Map<String, Object> data, String userId) {
        String meetingId = (String) data.get("meetingId");
        String shareType = (String) data.get("shareType");

        @SuppressWarnings("unchecked")
        List<String> userIds = (List<String>) data.get("userIds");
        if (userIds != null) {
            for (String targetUserId : userIds) {
                meetingMapper.insertMeetingShare(meetingId, targetUserId, shareType, userId);
            }
        }

        @SuppressWarnings("unchecked")
        List<String> deptIds = (List<String>) data.get("deptIds");
        if (deptIds != null) {
            for (String deptId : deptIds) {
                meetingMapper.insertMeetingShare(meetingId, deptId, "dept", userId);
            }
        }
    }

    @Override
    public void callDept(Map<String, Object> data, String userId) {
        String meetingId = (String) data.get("meetingId");

        @SuppressWarnings("unchecked")
        List<String> deptIds = (List<String>) data.get("deptIds");
        if (deptIds != null) {
            for (String deptId : deptIds) {
                meetingMapper.insertMeetingReminder(meetingId, "dept", deptId, userId);
            }
        }
    }

    @Override
    public void callUser(Map<String, Object> data, String userId) {
        String meetingId = (String) data.get("meetingId");

        @SuppressWarnings("unchecked")
        List<String> userIds = (List<String>) data.get("userIds");
        if (userIds != null) {
            for (String targetUserId : userIds) {
                meetingMapper.insertMeetingReminder(meetingId, "user", targetUserId, userId);
            }
        }
    }

    // ==================== 会议类型字典 ====================

    @Override
    public List<Map<String, String>> getMeetingTypeDict() {
        return Arrays.asList(
                Map.of("label", "周例会", "value", "1"),
                Map.of("label", "月度会议", "value", "2"),
                Map.of("label", "季度会议", "value", "3"),
                Map.of("label", "年度会议", "value", "4"),
                Map.of("label", "专题会议", "value", "5"),
                Map.of("label", "临时会议", "value", "6")
        );
    }
}
