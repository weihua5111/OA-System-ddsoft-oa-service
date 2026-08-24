package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.community.application.oa.dto.*;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;

import java.util.List;
import java.util.Map;

/**
 * OA项目管理应用服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProjectService {

    /**
     * 分页查询项目列表
     */
    IPage<FeOaProjectPO> findProjectPage(ProjectQueryDTO query);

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

    /**
     * 添加项目成员
     */
    void addMember(String projectId, MemberDTO member, String userId);

    /**
     * 移除项目成员
     */
    void removeMember(String id, String userId);

    /**
     * 查询项目成员列表
     */
    List<MemberDTO> findProjectMembers(String projectId);

    /**
     * 创建阶段
     */
    String createStage(String projectId, StageDTO stage, String userId);

    /**
     * 查询项目阶段列表
     */
    List<StageDTO> findProjectStages(String projectId);

    /**
     * 添加评论
     */
    String addComment(String projectId, CommentCreateDTO comment, String userId, String userName, String userPhoto);

    /**
     * 查询项目评论
     */
    List<CommentDTO> findProjectComments(String projectId);

    /**
     * 点赞项目
     */
    void likeProject(String projectId, String userId, String userName);

    /**
     * 取消点赞
     */
    void unlikeProject(String projectId, String userId);

    /**
     * 获取项目看板数据
     */
    Map<String, Object> getKanbanData(String projectId);

    /**
     * 获取项目甘特图数据
     */
    List<GanttTaskDTO> getGanttData(String projectId);

    /**
     * 获取日历事件
     */
    List<CalendarEventDTO> getCalendarEvents(String projectId, String startDate, String endDate);

    /**
     * 获取项目统计
     */
    ProjectStatisticsDTO getProjectStatistics(String userId);
}
