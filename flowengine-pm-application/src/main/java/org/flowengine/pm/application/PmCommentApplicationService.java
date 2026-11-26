package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.model.entity.PmComment;
import org.flowengine.pm.domain.model.entity.PmDocument;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.flowengine.pm.domain.repository.PmCommentRepository;
import org.flowengine.pm.domain.repository.PmDocumentRepository;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 多态评论应用服务（20261127-chenweihua，契约 05 §19）
 * <p>
 * projectId 一律从目标对象反查，杜绝跨项目挂评论；mentions 入参解析后去重发通知，
 * 同一评论同一人只一条；删除仅本人或项目负责人（superadmin 视为 owner）。
 */
@Service
@RequiredArgsConstructor
public class PmCommentApplicationService {

    private static final Set<String> TARGET_TYPES = Set.of("task", "risk", "issue", "change", "milestone", "document", "project");
    private static final int MAX_CONTENT_LENGTH = 2000;
    private static final int MAX_MENTIONS_LENGTH = 500;

    private final PmCommentRepository commentRepository;
    private final PmTaskRepository taskRepository;
    private final PmRiskRepository riskRepository;
    private final PmIssueRepository issueRepository;
    private final PmChangeRepository changeRepository;
    private final PmMilestoneRepository milestoneRepository;
    private final PmDocumentRepository documentRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmNoticeSender noticeSender;

    public List<PmComment> list(String targetType, Long targetId) {
        Long projectId = resolveProjectId(targetType, targetId);
        permission.requireView(projectId);
        LambdaQueryWrapper<PmComment> w = new LambdaQueryWrapper<>();
        w.eq(PmComment::getTargetType, targetType);
        w.eq(PmComment::getTargetId, targetId);
        w.orderByAsc(PmComment::getCreateTime).orderByAsc(PmComment::getId);
        return commentRepository.selectList(w);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmComment entity, List<Long> mentionIds) {
        Long projectId = resolveProjectId(entity.getTargetType(), entity.getTargetId());
        if (entity.getProjectId() != null && !entity.getProjectId().equals(projectId)) {
            throw new ServiceException("projectId 与评论对象所属项目不一致");
        }
        entity.setProjectId(projectId);
        if (StringUtils.isBlank(entity.getContent())) {
            throw new ServiceException("评论内容不能为空");
        }
        if (entity.getContent().length() > MAX_CONTENT_LENGTH) {
            throw new ServiceException("评论内容最多 " + MAX_CONTENT_LENGTH + " 个字符");
        }
        if (entity.getParentId() != null) {
            PmComment parent = commentRepository.selectById(entity.getParentId());
            if (parent == null || !parent.getTargetType().equals(entity.getTargetType())
                    || !parent.getTargetId().equals(entity.getTargetId())) {
                throw new ServiceException("回复的评论不存在或不属于同一对象");
            }
        }
        permission.requireWritable(projectId);
        permission.require(projectId, "comment:add");
        entity.setCreatorId(LoginHelper.getUserId());
        entity.setCreatorName(LoginHelper.getNickName());
        // 去重 + 排除自己，避免同一人收多条或自己@自己
        Set<Long> receivers = new LinkedHashSet<>();
        if (mentionIds != null) {
            for (Long uid : mentionIds) {
                if (uid != null && !uid.equals(entity.getCreatorId())) {
                    receivers.add(uid);
                }
            }
        }
        String mentions = receivers.stream().map(String::valueOf).collect(Collectors.joining(","));
        if (mentions.length() > MAX_MENTIONS_LENGTH) {
            throw new ServiceException("@提及人数过多");
        }
        entity.setMentions(mentions.isEmpty() ? null : mentions);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        commentRepository.insert(entity);
        activityRecorder.record(projectId, entity.getTargetType(), entity.getTargetId(), "comment", null);
        String preview = entity.getContent().length() > 200
                ? entity.getContent().substring(0, 200) + "…" : entity.getContent();
        for (Long uid : receivers) {
            noticeSender.send(uid, projectId, "comment_mention", "评论中提到了你", preview,
                    entity.getTargetType(), entity.getTargetId());
        }
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的评论");
        }
        List<PmComment> comments = commentRepository.selectByIds(ids);
        Long userId = LoginHelper.getUserId();
        for (PmComment c : comments) {
            permission.requireWritable(c.getProjectId());
            if (!userId.equals(c.getCreatorId()) && !"owner".equals(permission.roleOf(c.getProjectId()))) {
                throw new ServiceException("仅本人或项目负责人可删除评论", 403);
            }
        }
        commentRepository.deleteByIds(ids);
        for (PmComment c : comments) {
            activityRecorder.record(c.getProjectId(), c.getTargetType(), c.getTargetId(), "comment_delete", null);
        }
    }

    /** 多态目标存在性校验并反查项目；对象不存在即业务异常 */
    private Long resolveProjectId(String targetType, Long targetId) {
        if (StringUtils.isBlank(targetType) || !TARGET_TYPES.contains(targetType)) {
            throw new ServiceException("对象类型只能是 task/risk/issue/change/milestone/document/project");
        }
        if (targetId == null) {
            throw new ServiceException("targetId 不能为空");
        }
        Long projectId = switch (targetType) {
            case "task" -> {
                PmTask t = taskRepository.selectById(targetId);
                yield t == null ? null : t.getProjectId();
            }
            case "risk" -> {
                PmRisk r = riskRepository.selectById(targetId);
                yield r == null ? null : r.getProjectId();
            }
            case "issue" -> {
                PmIssue i = issueRepository.selectById(targetId);
                yield i == null ? null : i.getProjectId();
            }
            case "change" -> {
                PmChange c = changeRepository.selectById(targetId);
                yield c == null ? null : c.getProjectId();
            }
            case "milestone" -> {
                PmMilestone m = milestoneRepository.selectById(targetId);
                yield m == null ? null : m.getProjectId();
            }
            case "document" -> {
                PmDocument d = documentRepository.selectById(targetId);
                yield d == null ? null : d.getProjectId();
            }
            case "project" -> permission.requireProject(targetId).getId();
            default -> null;
        };
        if (projectId == null) {
            throw new ServiceException("评论对象不存在或已被删除");
        }
        return projectId;
    }
}