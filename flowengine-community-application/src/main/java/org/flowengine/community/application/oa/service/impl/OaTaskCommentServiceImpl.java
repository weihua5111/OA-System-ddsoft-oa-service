package org.flowengine.community.application.oa.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.service.OaTaskCommentService;
import org.flowengine.community.domain.repository.oa.TaskCommentRepository;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * OA任务评论服务实现
 * <p>
 * 显式 bean 名 "communityOaTaskCommentServiceImpl" 是为了和
 * org.flowengine.oaproject.task.application.service.impl.OaTaskCommentServiceImpl
 * 区分开——两个 Impl 类同名，Spring 默认按类名生成 bean 名时会冲突。
 */
@Service("communityOaTaskCommentServiceImpl")
@RequiredArgsConstructor
public class OaTaskCommentServiceImpl implements OaTaskCommentService {

    private final TaskCommentRepository commentRepository;
    private final OaCacheService cacheService;

    @Override
    public IPage<Map<String, Object>> findCommentPage(String taskId, int pageNo, int pageSize) {
        return commentRepository.selectPageByTask(new Page<>(pageNo, pageSize), taskId);
    }

    @Override
    public List<Map<String, Object>> findCommentList(String taskId) {
        return commentRepository.selectListByTask(taskId);
    }

    @Override
    public Map<String, Object> findCommentDetail(String id) {
        return commentRepository.findById(id).orElse(null);
    }

    @Override
    public List<Map<String, Object>> findCommentTree(String taskId) {
        List<Map<String, Object>> topLevel = commentRepository.selectTopLevelByTask(taskId);
        for (Map<String, Object> comment : topLevel) {
            String id = String.valueOf(comment.get("id"));
            comment.put("replies", commentRepository.selectRepliesByParentId(id));
        }
        return topLevel;
    }

    @Override
    @Transactional
    public String createComment(Map<String, Object> data, String userId, String userName, String userPhoto) {
        data.put("id", UUID.randomUUID().toString());
        data.put("userId", userId);
        data.put("userName", userName);
        data.put("userPhoto", userPhoto);
        data.put("likeNum", 0);
        data.put("createBy", userId);
        data.put("createTime", LocalDateTime.now());
        data.put("delFlag", "0");

        commentRepository.insert(data);

        Object taskId = data.get("taskId");
        if (taskId != null) {
            cacheService.evictTaskDetailCache(taskId.toString());
        }
        return data.get("id").toString();
    }

    @Override
    @Transactional
    public String replyComment(Map<String, Object> data, String userId, String userName, String userPhoto) {
        Object parentId = data.get("parentId");
        if (parentId != null) {
            var parent = commentRepository.findById(parentId.toString()).orElse(null);
            if (parent != null) {
                data.put("taskId", parent.get("taskId"));
                data.put("taskTitle", parent.get("taskTitle"));
                data.put("replyerId", parent.get("userId"));
                data.put("replyerName", parent.get("userName"));
            }
        }
        return createComment(data, userId, userName, userPhoto);
    }

    @Override
    @Transactional
    public void updateComment(String id, String content, String userId) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("content", content);
        data.put("updateBy", userId);
        data.put("updateTime", LocalDateTime.now());
        commentRepository.updateById(data);

        var existing = commentRepository.findById(id).orElse(null);
        if (existing != null && existing.get("taskId") != null) {
            cacheService.evictTaskDetailCache(existing.get("taskId").toString());
        }
    }

    @Override
    @Transactional
    public void deleteComment(String id, String userId) {
        var existing = commentRepository.findById(id).orElse(null);
        commentRepository.deleteById(id);

        if (existing != null && existing.get("taskId") != null) {
            cacheService.evictTaskDetailCache(existing.get("taskId").toString());
        }
    }

    @Override
    @Transactional
    public void likeComment(String id) {
        commentRepository.incrementLike(id);
    }

    @Override
    @Transactional
    public void unlikeComment(String id) {
        commentRepository.decrementLike(id);
    }
}
