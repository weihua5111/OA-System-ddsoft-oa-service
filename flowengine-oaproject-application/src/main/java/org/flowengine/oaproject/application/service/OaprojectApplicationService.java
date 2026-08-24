package org.flowengine.oaproject.application.service;

import jakarta.validation.Valid;
import org.flowengine.common.result.R;

import java.util.List;

/**
 * OA项目管理应用服务接口
 * <p>
 * 定义项目、任务、会议等核心业务的应用服务契约
 *
 * @author 陈伟华
 * @since JDK 25
 * @date 2026-04-13
 */
public interface OaprojectApplicationService {

    // ==================== 项目管理 ====================

    /**
     * 创建项目
     *
     * @param projectName 项目名称
     * @param description 项目描述
     * @param ownerId 负责人ID
     * @return 项目ID
     */
    R<String> createProject(String projectName, String description, Long ownerId);

    /**
     * 更新项目信息
     *
     * @param projectId 项目ID
     * @param projectName 项目名称
     * @param description 项目描述
     * @return 是否成功
     */
    R<Boolean> updateProject(String projectId, String projectName, String description);

    /**
     * 删除项目
     *
     * @param projectId 项目ID
     * @return 是否成功
     */
    R<Boolean> deleteProject(String projectId);

    /**
     * 根据ID获取项目详情
     *
     * @param projectId 项目ID
     * @return 项目详情
     */
    R<Object> getProjectById(String projectId);

    /**
     * 获取用户参与的所有项目列表
     *
     * @param userId 用户ID
     * @return 项目列表
     */
    R<List<Object>> listProjects(Long userId);

    // ==================== 任务管理 ====================

    /**
     * 创建任务
     *
     * @param projectId 所属项目ID
     * @param taskName 任务名称
     * @param assigneeId 负责人ID
     * @return 任务ID
     */
    R<String> createTask(String projectId, String taskName, Long assigneeId);

    /**
     * 更新任务信息
     *
     * @param taskId 任务ID
     * @param taskName 任务名称
     * @param description 任务描述
     * @return 是否成功
     */
    R<Boolean> updateTask(String taskId, String taskName, String description);

    /**
     * 删除任务
     *
     * @param taskId 任务ID
     * @return 是否成功
     */
    R<Boolean> deleteTask(String taskId);

    /**
     * 根据ID获取任务详情
     *
     * @param taskId 任务ID
     * @return 任务详情
     */
    R<Object> getTaskById(String taskId);

    /**
     * 获取项目下的所有任务列表
     *
     * @param projectId 项目ID
     * @return 任务列表
     */
    R<List<Object>> listTasks(String projectId);

    /**
     * 完成任务
     *
     * @param taskId 任务ID
     * @return 是否成功
     */
    R<Boolean> completeTask(String taskId);

    /**
     * 分配任务
     *
     * @param taskId 任务ID
     * @param assigneeId 负责人ID
     * @return 是否成功
     */
    R<Boolean> assignTask(String taskId, Long assigneeId);

    // ==================== 会议管理 ====================

    /**
     * 创建会议
     *
     * @param meetingTitle 会议标题
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param hostId 主持人ID
     * @return 会议ID
     */
    R<String> createMeeting(String meetingTitle, String startTime, String endTime, Long hostId);

    /**
     * 更新会议信息
     *
     * @param meetingId 会议ID
     * @param meetingTitle 会议标题
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 是否成功
     */
    R<Boolean> updateMeeting(String meetingId, String meetingTitle, String startTime, String endTime);

    /**
     * 删除会议
     *
     * @param meetingId 会议ID
     * @return 是否成功
     */
    R<Boolean> deleteMeeting(String meetingId);

    /**
     * 根据ID获取会议详情
     *
     * @param meetingId 会议ID
     * @return 会议详情
     */
    R<Object> getMeetingById(String meetingId);

    /**
     * 获取用户参与的所有会议列表
     *
     * @param userId 用户ID
     * @return 会议列表
     */
    R<List<Object>> listMeetings(Long userId);

    /**
     * 取消会议
     *
     * @param meetingId 会议ID
     * @return 是否成功
     */
    R<Boolean> cancelMeeting(String meetingId);
}