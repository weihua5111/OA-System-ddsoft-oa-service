package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingPO;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingRoomPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * OA会议Mapper
 * 
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaMeetingMapper extends BaseMapper<OaMeetingPO> {

    // ==================== 会议查询 ====================

    /**
     * 分页查询会议列表
     */
    IPage<OaMeetingPO> selectMeetingPage(Page<?> page,
                                         @Param("keyword") String keyword,
                                         @Param("status") String status,
                                         @Param("roomId") String roomId,
                                         @Param("beginBeginDate") String beginBeginDate,
                                         @Param("endBeginDate") String endBeginDate);

    /**
     * 根据ID查询会议详情
     */
    OaMeetingPO selectMeetingDetailById(@Param("id") String id);

    /**
     * 查询会议统计
     */
    List<Map<String, Object>> selectMeetingCount(@Param("status") String status);

    // ==================== 会议室CRUD ====================

    /**
     * 查询会议室列表
     */
    List<OaMeetingRoomPO> selectMeetingRoomList(@Param("name") String name,
                                                @Param("device") String device,
                                                @Param("capacity") Integer capacity,
                                                @Param("companyId") String companyId);

    /**
     * 根据ID查询会议室
     */
    OaMeetingRoomPO selectMeetingRoomById(@Param("id") String id);

    /**
     * 插入会议室
     */
    int insertMeetingRoom(@Param("room") OaMeetingRoomPO room);

    /**
     * 更新会议室
     */
    int updateMeetingRoom(@Param("room") OaMeetingRoomPO room);

    /**
     * 删除会议室
     */
    int deleteMeetingRoom(@Param("id") String id);

    /**
     * 查询会议室占用情况
     */
    List<Map<String, Object>> selectMeetingRoomUsage(@Param("roomId") String roomId);

    /**
     * 查询空闲会议室
     * 根据指定时间段查询可用的会议室
     * 排除已预定的会议室
     */
    List<OaMeetingRoomPO> selectFreeMeetingRoomList(@Param("beginDate") String beginDate,
                                                   @Param("endDate") String endDate,
                                                   @Param("beginTime") String beginTime,
                                                   @Param("endTime") String endTime);

    // ==================== 会议状态更新 ====================

    /**
     * 更新会议状态
     */
    int updateMeetingStatus(@Param("id") String id, @Param("status") String status);

    // ==================== 会议签到 ====================

    /**
     * 插入会议签到记录
     */
    int insertMeetingSignin(@Param("meetingId") String meetingId, 
                           @Param("userId") String userId, 
                           @Param("signTime") LocalDateTime signTime);

    // ==================== 会议参与人 ====================

    /**
     * 查询会议参与人列表
     */
    List<Map<String, Object>> selectMeetingPersonList(@Param("meetingId") String meetingId);

    /**
     * 新增/更新会议参与人
     */
    int upsertMeetingPerson(@Param("meetingId") String meetingId,
                            @Param("userId") String userId,
                            @Param("type") String type,
                            @Param("joinFlag") String joinFlag,
                            @Param("memo") String memo);

    // ==================== 会议参与部门 ====================

    /**
     * 查询会议参与部门列表
     */
    List<Map<String, Object>> selectMeetingDeptList(@Param("meetingId") String meetingId);

    /**
     * 新增/更新会议参与部门
     */
    int upsertMeetingDept(@Param("meetingId") String meetingId,
                          @Param("deptId") String deptId,
                          @Param("memo") String memo);

    /**
     * 查询会议部门人员列表
     */
    List<Map<String, Object>> selectMeetingDeptPersonList(@Param("meetingId") String meetingId);

    // ==================== 会议议程 ====================

    /**
     * 查询会议议程列表
     */
    List<Map<String, Object>> selectMeetingAgendaList(@Param("meetingId") String meetingId);

    /**
     * 新增会议议程
     * 输入参数：meetingId, sort, title, content, conclusion, reportDeptId, reportUserId
     * 返回：新建议程ID
     */
    int insertMeetingAgenda(@Param("meetingId") String meetingId,
                           @Param("sort") String sort,
                           @Param("title") String title,
                           @Param("content") String content,
                           @Param("conclusion") String conclusion,
                           @Param("reportDeptId") String reportDeptId,
                           @Param("reportUserId") String reportUserId,
                           @Param("userId") String userId);

    /**
     * 更新会议议程
     * 输入参数：id, title, content, conclusion, reportDeptId, reportUserId
     */
    int updateMeetingAgenda(@Param("id") String id,
                           @Param("title") String title,
                           @Param("content") String content,
                           @Param("conclusion") String conclusion,
                           @Param("reportDeptId") String reportDeptId,
                           @Param("reportUserId") String reportUserId,
                           @Param("userId") String userId);

    /**
     * 删除会议议程（逻辑删除）
     * 输入参数：id（议程ID）
     */
    int deleteMeetingAgenda(@Param("id") String id);

    // ==================== 会议投票 ====================

    /**
     * 查询投票详情
     */
    Map<String, Object> selectMeetingVote(@Param("id") String id);

    /**
     * 查询投票结果列表
     */
    List<Map<String, Object>> selectMeetingVoteResultList(@Param("voteId") String voteId);

    /**
     * 新增投票
     */
    int insertMeetingVote(@Param("agendaId") String agendaId,
                        @Param("content") String content,
                        @Param("userId") String userId);

    /**
     * 删除投票（逻辑删除）
     */
    int deleteMeetingVote(@Param("id") String id);

    /**
     * 用户投票（新增或更新）
     */
    int upsertMeetingVotePerson(@Param("voteId") String voteId,
                               @Param("userId") String userId,
                               @Param("voteResult") String voteResult);

    // ==================== 交办事项 ====================

    /**
     * 查询交办事项列表
     */
    List<Map<String, Object>> selectMeetingMatterList(@Param("agendaId") String agendaId);

    /**
     * 新增交办事项
     */
    int insertMeetingMatter(@Param("agendaId") String agendaId,
                           @Param("content") String content,
                           @Param("userId") String userId);

    /**
     * 更新交办事项
     */
    int updateMeetingMatter(@Param("id") String id,
                           @Param("content") String content,
                           @Param("userId") String userId);

    /**
     * 删除交办事项（逻辑删除）
     */
    int deleteMeetingMatter(@Param("id") String id);

    /**
     * 查询交办事项负责人
     */
    List<Map<String, Object>> selectMeetingMatterPersonList(@Param("matterId") String matterId);

    /**
     * 新增交办事项负责人
     */
    int insertMeetingMatterPerson(@Param("matterId") String matterId,
                                 @Param("userId") String userId,
                                 @Param("userId") String createUserId);

    /**
     * 删除交办事项负责人
     */
    int deleteMeetingMatterPerson(@Param("matterId") String matterId);

    // ==================== 提前提醒配置 ====================

    /**
     * 查询提前提醒配置
     */
    Integer selectUpcomingMinutes();

    /**
     * 保存提前提醒配置（Upsert）
     */
    int upsertUpcomingMinutes(@Param("minutes") int minutes, @Param("userId") String userId);

    // ==================== Excel导出 ====================

    /**
     * 查询所有会议（用于导出）
     */
    List<Map<String, Object>> selectAllMeetingForExport();

    // ==================== 会议逻辑删除 ====================

    /**
     * 逻辑删除会议（更新 del_flag = 1）
     */
    int updateMeetingDelFlag(@Param("id") String id);

    // ==================== 会议纪要 ====================

    /**
     * 查询会议纪要
     */
    Map<String, Object> selectMeetingMinutes(@Param("meetingId") String meetingId);

    /**
     * 插入会议纪要
     */
    int insertMeetingMinutes(@Param("meetingId") String meetingId,
                            @Param("content") String content,
                            @Param("memo") String memo,
                            @Param("userId") String userId);

    // ==================== 会议日志 ====================

    /**
     * 查询会议操作日志
     */
    List<Map<String, Object>> selectMeetingLog(@Param("tableId") String tableId);

    // ==================== 会议分享 ====================

    /**
     * 插入会议分享记录
     */
    int insertMeetingShare(@Param("meetingId") String meetingId,
                           @Param("targetId") String targetId,
                           @Param("shareType") String shareType,
                           @Param("userId") String userId);

    // ==================== 会议催办 ====================

    /**
     * 插入会议催办记录
     */
    int insertMeetingReminder(@Param("meetingId") String meetingId,
                               @Param("remindType") String remindType,
                               @Param("targetId") String targetId,
                               @Param("userId") String userId);
}
