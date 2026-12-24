package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.oaproject.task.application.converter.TaskConverter;
import org.flowengine.oaproject.task.application.dto.OaTaskCommentCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCommentVO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyCreateDTO;
import org.flowengine.oaproject.task.application.service.OaTaskCommentService;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskNotifyService;
import org.flowengine.oaproject.task.domain.model.CollabTaskComment;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.model.CollabTaskMember;
import org.flowengine.oaproject.task.domain.repository.CollabTaskCommentStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskMemberStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 任务评论服务实现（补齐空壳桩，真实持久化）。
 *
 * <p>基于 MyBatis-Plus {@link CollabTaskCommentStorePort} 落库到 collab_task_comment；
 * 支持楼中楼(parentId)、点赞计数、内外可见范围过滤与逻辑删除。
 *
 */
@Slf4j
@Service("oaProjectTaskCommentServiceImpl")
public class OaTaskCommentServiceImpl implements OaTaskCommentService {

    /** 普通评论类型 */
    private static final String TYPE_NORMAL = "1";

    private final CollabTaskCommentStorePort commentPort;
    private final CollabTaskStorePort taskPort;
    private final OaTaskNotifyService notifyService;
    private final OaTaskLogService taskLogService;
    private final CollabTaskMemberStorePort memberPort;

    public OaTaskCommentServiceImpl(CollabTaskCommentStorePort commentPort,
                                    CollabTaskStorePort taskPort,
                                    OaTaskNotifyService notifyService,
                                    OaTaskLogService taskLogService,
                                    CollabTaskMemberStorePort memberPort) {
        this.commentPort = commentPort;
        this.taskPort = taskPort;
        this.notifyService = notifyService;
        this.taskLogService = taskLogService;
        this.memberPort = memberPort;
    }

    @Override
    public List<OaTaskCommentVO> getCommentTree(Long taskId) {
        // 一次查出该任务的顶层评论，楼中楼由前端按 parentId 组装；这里按创建时间正序稳定展示
        List<CollabTaskComment> top = queryComments(taskId, null, 0, 500);
        return top.stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<OaTaskCommentVO> getCommentPage(Long taskId, int pageNo, int pageSize) {
        int start = Math.max(0, (pageNo - 1) * pageSize);
        return queryComments(taskId, null, start, pageSize)
                .stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public Long createComment(OaTaskCommentCreateDTO dto, Long userId, String userName, String userPhoto) {
        CollabTaskComment po = commentPort.create();
        po.setTaskId(dto.taskId());
        po.setContent(dto.comment());
        po.setParentId(null);
        po.setType(TYPE_NORMAL);
        po.setScope("inner");
        po.setLikeCount(0);
        po.setUserId(userId);
        po.setUserName(userName);
        po.setUserPhoto(userPhoto);
        po.setAtUsers(TaskConverter.joinLong(dto.atUsers()));
        po.setCreateBy(userId);
        commentPort.insert(po);
        notifyComment(dto.taskId(), dto.atUsers(), userId, userName, dto.comment());
        // 补操作日志：发表评论
        taskLogService.record(dto.taskId(), "comment", "发表评论", null, dto.comment(), userId, userName);
        return po.getId();
    }

    @Override
    public Long replyComment(Long parentId, OaTaskCommentCreateDTO dto, Long userId, String userName, String userPhoto) {
        CollabTaskComment po = commentPort.create();
        po.setTaskId(dto.taskId());
        po.setContent(dto.comment());
        po.setParentId(parentId);
        po.setType(TYPE_NORMAL);
        po.setScope("inner");
        po.setLikeCount(0);
        po.setUserId(userId);
        po.setUserName(userName);
        po.setUserPhoto(userPhoto);
        po.setAtUsers(TaskConverter.joinLong(dto.atUsers()));
        po.setCreateBy(userId);
        commentPort.insert(po);
        notifyComment(dto.taskId(), dto.atUsers(), userId, userName, dto.comment());
        // 补操作日志：回复评论
        taskLogService.record(dto.taskId(), "comment", "回复评论", null, dto.comment(), userId, userName);
        return po.getId();
    }

    @Override
    public void updateComment(Long id, String comment, Long userId) {
        CollabTaskComment po = commentPort.selectById(id);
        if (po == null || !Objects.equals(po.getUserId(), userId)) {
            throw new org.flowengine.common.core.exception.ServiceException("评论不存在或无权限修改");
        }
        // 先捕获旧内容，供操作日志 before/after 展示
        String before = po.getContent();
        po.setContent(comment);
        po.setUpdateBy(userId);
        commentPort.updateById(po);
        // 补操作日志：编辑评论
        taskLogService.record(po.getTaskId(), "comment", "编辑评论", before, comment,
                userId, LoginHelper.getUsername());
    }

    @Override
    public void deleteComment(Long id, Long userId) {
        CollabTaskComment po = commentPort.selectById(id);
        if (po == null) {
            return;
        }
        if (!Objects.equals(po.getUserId(), userId)) {
            throw new org.flowengine.common.core.exception.ServiceException("无权限删除该评论");
        }
        commentPort.deleteById(id);
        // 补操作日志：删除评论
        taskLogService.record(po.getTaskId(), "comment", "删除评论", po.getContent(), null,
                userId, LoginHelper.getUsername());
    }

    @Override
    public void likeComment(Long id) {
        CollabTaskComment po = commentPort.selectById(id);
        if (po != null) {
            po.setLikeCount(po.getLikeCount() == null ? 1 : po.getLikeCount() + 1);
            commentPort.updateById(po);
            // 补操作日志：点赞评论（操作人取登录态）
            taskLogService.record(po.getTaskId(), "comment", "点赞评论", null,
                    String.valueOf(po.getLikeCount()), LoginHelper.getUserId(), LoginHelper.getUsername());
        }
    }

    @Override
    public void unlikeComment(Long id) {
        CollabTaskComment po = commentPort.selectById(id);
        if (po != null && po.getLikeCount() != null && po.getLikeCount() > 0) {
            po.setLikeCount(po.getLikeCount() - 1);
            commentPort.updateById(po);
            // 补操作日志：取消点赞（操作人取登录态）
            taskLogService.record(po.getTaskId(), "comment", "取消点赞", null,
                    String.valueOf(po.getLikeCount()), LoginHelper.getUserId(), LoginHelper.getUsername());
        }
    }

    @Override
    public void batchDeleteComments(List<Long> ids, Long userId) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        // 仅删除当前用户自己的评论，避免越权； 改留 PO 以便删除后逐条补操作日志
        List<CollabTaskComment> own = ids.stream()
                .map(commentPort::selectById)
                .filter(po -> po != null && Objects.equals(po.getUserId(), userId))
                .collect(Collectors.toList());
        if (!own.isEmpty()) {
            commentPort.deleteBatchIds(own.stream()
                    .map(CollabTaskComment::getId).collect(Collectors.toList()));
            // 补操作日志：删除评论（批量逐条留痕）
            for (CollabTaskComment po : own) {
                taskLogService.record(po.getTaskId(), "comment", "删除评论", po.getContent(), null,
                        userId, LoginHelper.getUsername());
            }
        }
    }

    @Override
    public Map<String, Object> addCommentFromCapability(String tenantId, Long userId, String userName,
                                                        Long taskId, String content) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "OaTaskCommentService.addComment");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        if (taskId == null) {
            throw new ServiceException("taskId 不能为空");
        }
        if (content == null || content.trim().isEmpty()) {
            throw new ServiceException("评论内容不能为空");
        }
        if (content.length() > 5000) {
            throw new ServiceException("评论内容不能超过 5000 字");
        }
        CollabTask task = taskPort.selectById(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在: id=" + taskId);
        }
        if (!isTaskScopeVisible(task, userId)) {
            throw new ServiceException("无权访问该任务: id=" + taskId);
        }
        Long commentId = createComment(new OaTaskCommentCreateDTO(taskId, content, null), userId, userName, null);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("commentId", String.valueOf(commentId));
        out.put("created", true);
        return out;
    }

    /** 能力侧 TASK_SCOPE 可见性：负责人 / 创建人 / createBy / 任务成员。 */
    private boolean isTaskScopeVisible(CollabTask task, Long userId) {
        if (Objects.equals(task.getOwnerId(), userId)
                || Objects.equals(task.getCreatorId(), userId)
                || Objects.equals(task.getCreateBy(), userId)) {
            return true;
        }
        return memberPort.selectCount(new QueryWrapper<CollabTaskMember>()
                .eq("task_id", task.getId())
                .eq("user_id", userId)) > 0;
    }

    /** 按任务 + 父评论 + 分页查询评论。 */
    private List<CollabTaskComment> queryComments(Long taskId, Long parentId, int offset, int limit) {
        return commentPort.selectList(new QueryWrapper<CollabTaskComment>()
                        .eq("task_id", taskId)
                        .eq(parentId == null, "parent_id", parentId)
                        .last(limit > 0 ? "LIMIT " + limit + " OFFSET " + offset : "")
                        .orderByAsc("id"));
    }

    private OaTaskCommentVO toVO(CollabTaskComment po) {
        return new OaTaskCommentVO(po.getId(), po.getTaskId(), po.getParentId(), po.getContent(),
                po.getUserId(), po.getUserName(), po.getScope(), po.getLikeCount(),
                TaskConverter.toLongList(po.getAtUsers()), po.getCreateTime());
    }

    /**
     * P1-03：评论通知——@提及的用户 + 任务负责人（排除评论者本人）。
     * 旁路副作用：失败仅记日志，不影响评论落库。
     */
    private void notifyComment(Long taskId, List<Long> atUsers, Long userId, String userName, String content) {
        try {
            CollabTask task = taskPort.selectById(taskId);
            if (task == null) {
                return;
            }
            List<Long> targets = new ArrayList<>(atUsers == null ? List.of() : atUsers);
            targets.add(task.getOwnerId());
            String plain = content == null ? "" : content.replaceAll("<[^>]+>", " ");
            final String preview = plain.length() > 100 ? plain.substring(0, 100) + "…" : plain;
            List<OaTaskNotifyCreateDTO> dtos = targets.stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .filter(uid -> !Objects.equals(uid, userId))
                    .map(uid -> new OaTaskNotifyCreateDTO(uid, taskId,
                            (atUsers != null && atUsers.contains(uid) ? "有人在评论中@你" : "任务新评论"),
                            userName + " 评论了「" + task.getTitle() + "」：" + preview,
                            "system", 1, "comment", taskId, "comment:" + taskId))
                    .collect(Collectors.toList());
            notifyService.sendBatch(dtos);
        } catch (Exception e) {
            log.error("[collab-task] 评论通知发送失败 taskId={}", taskId, e);
        }
    }
}