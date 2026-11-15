package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.converter.TaskConverter;
import org.flowengine.oaproject.task.application.dto.OaTaskVO;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.flowengine.oaproject.task.application.service.OaTaskSearchService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskCommentPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskCommentMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 任务全文检索实现（P2-13）
 *
 * <p>标题/描述/编号 ILIKE（pg_trgm GIN 索引在迁移中容错创建，可用时自动加速）；
 * 评论内容命中后回溯任务。数据范围与字段脱敏与主查询同口径。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskSearchServiceImpl implements OaTaskSearchService {

    private final CollabTaskMapper taskMapper;
    private final CollabTaskCommentMapper commentMapper;
    private final OaTaskPermService permService;

    public OaTaskSearchServiceImpl(CollabTaskMapper taskMapper,
                                   CollabTaskCommentMapper commentMapper,
                                   OaTaskPermService permService) {
        this.taskMapper = taskMapper;
        this.commentMapper = commentMapper;
        this.permService = permService;
    }

    @Override
    public List<OaTaskVO> search(String keyword, int limit) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        String kw = keyword.trim();
        int cap = Math.max(1, Math.min(limit, 100));
        Set<Long> ids = new LinkedHashSet<>();
        // 标题/描述/编号
        taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                        .and(w -> w.like(CollabTaskPO::getTitle, kw)
                                .or().like(CollabTaskPO::getDescription, kw)
                                .or().like(CollabTaskPO::getTaskNo, kw))
                        .last("LIMIT " + cap))
                .forEach(t -> ids.add(t.getId()));
        // 评论内容命中回溯任务
        if (ids.size() < cap) {
            commentMapper.selectList(Wrappers.<CollabTaskCommentPO>lambdaQuery()
                            .like(CollabTaskCommentPO::getContent, kw)
                            .last("LIMIT " + cap))
                    .forEach(c -> ids.add(c.getTaskId()));
        }
        if (ids.isEmpty()) {
            return List.of();
        }
        Long uid = LoginHelper.getUserId();
        String role = permService.roleOf(uid);
        boolean privileged = OaTaskPermService.ROLE_SYSTEM.equals(role) || OaTaskPermService.ROLE_LEADER.equals(role);
        boolean hideCost = !permService.canViewField(uid, "cost");
        boolean hideProject = !permService.canViewField(uid, "project");
        List<CollabTaskPO> tasks = taskMapper.selectBatchIds(ids);
        List<OaTaskVO> out = new ArrayList<>();
        for (CollabTaskPO t : tasks) {
            if (!privileged && !isRelated(t, uid)) {
                continue;
            }
            out.add(TaskConverter.maskSensitive(TaskConverter.toVO(t), hideCost, hideProject));
            if (out.size() >= cap) {
                break;
            }
        }
        return out;
    }

    private boolean isRelated(CollabTaskPO t, Long uid) {
        if (uid == null) {
            return false;
        }
        String id = String.valueOf(uid);
        return uid.equals(t.getOwnerId()) || uid.equals(t.getCreatorId())
                || containsId(t.getParticipantIds(), id) || containsId(t.getCcIds(), id);
    }

    private boolean containsId(String csv, String id) {
        if (csv == null || csv.isBlank()) {
            return false;
        }
        return ("," + csv + ",").contains("," + id + ",");
    }
}