package org.flowengine.community.facade;

import org.flowengine.community.facade.dto.*;

import java.util.List;
import java.util.Map;

/**
 * 项目管理Facade接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProjectFacade {

    // ==================== 项目基础CRUD ====================

    /**
     * 分页查询项目列表
     */
    ProjectPageVO findProjectPage(ProjectQueryDTO query);

    /**
     * 查询项目详情
     */
    ProjectDetailDTO findProjectDetail(String id, String userId);

    /**
     * 创建项目
     */
    String createProject(ProjectCreateDTO dto, String userId);

    /**
     * 更新项目
     */
    void updateProject(String id, ProjectCreateDTO dto, String userId);

    /**
     * 删除项目
     */
    void deleteProject(String id, String userId);

    /**
     * 更新项目状态
     */
    void updateProjectStatus(String id, String status, String userId);

    /**
     * 冻结/解冻项目
     */
    void updateProjectLock(String id, boolean lock, String userId);

    // ==================== 成员管理 ====================

    /**
     * 查询项目成员列表
     */
    List<MemberDTO> findProjectMembers(String projectId);

    /**
     * 添加项目成员
     */
    void addMember(String projectId, MemberDTO member, String userId);

    /**
     * 移除项目成员
     */
    void removeMember(String id, String userId);

    // ==================== 阶段管理 ====================

    /**
     * 查询项目阶段列表
     */
    List<StageDTO> findProjectStages(String projectId);

    /**
     * 创建阶段
     */
    String createStage(String projectId, StageDTO stage, String userId);

    // ==================== 评论管理 ====================

    /**
     * 查询项目评论列表
     */
    List<CommentDTO> findProjectComments(String projectId);

    /**
     * 添加评论
     */
    String addComment(String projectId, CommentCreateDTO comment, String userId, String userName, String userPhoto);

    /**
     * 点赞项目
     */
    void likeProject(String projectId, String userId, String userName);

    /**
     * 取消点赞
     */
    void unlikeProject(String projectId, String userId);

    // ==================== 视图数据 ====================

    /**
     * 获取看板数据
     */
    Map<String, Object> getKanbanData(String projectId);

    /**
     * 获取甘特图数据
     */
    List<GanttTaskDTO> getGanttData(String projectId);

    /**
     * 获取日历事件
     */
    List<CalendarEventDTO> getCalendarEvents(String projectId, String startDate, String endDate);

    // ==================== 统计面板 ====================

    /**
     * 获取项目统计
     */
    ProjectStatisticsDTO getProjectStatistics(String userId);

    /**
     * 项目分页VO
     */
    record ProjectPageVO(
        long total,
        long pageNo,
        long pageSize,
        List<ProjectItemVO> records
    ) {}

    /**
     * 项目项VO
     */
    record ProjectItemVO(
        String id,
        String projectNo,
        String name,
        String title,
        String status,
        String leaderName,
        Integer progress,
        String beginDate,
        String endDate
    ) {}
}
