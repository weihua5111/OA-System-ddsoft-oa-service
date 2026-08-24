package org.flowengine.community.infrastructure.oa.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.community.domain.repository.oa.TaskCommentRepository;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskCommentMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskCommentPO;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 任务评论仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
public class TaskCommentRepositoryImpl implements TaskCommentRepository {

    private final OaTaskCommentMapper commentMapper;

    public TaskCommentRepositoryImpl(OaTaskCommentMapper commentMapper) {
        this.commentMapper = commentMapper;
    }

    @Override
    public IPage<Map<String, Object>> selectPageByTask(Page<?> page, String taskId) {
        return new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page.getCurrent(), page.getSize());
    }

    @Override
    public List<Map<String, Object>> selectListByTask(String taskId) {
        return commentMapper.selectTaskCommentList(taskId)
            .stream().map(this::poToMap)
            .collect(Collectors.toList());
    }

    @Override
    public List<Map<String, Object>> selectTopLevelByTask(String taskId) {
        return commentMapper.selectTopLevelComments(taskId)
            .stream().map(this::poToMap)
            .collect(Collectors.toList());
    }

    @Override
    public List<Map<String, Object>> selectRepliesByParentId(String parentId) {
        return commentMapper.selectRepliesByParentId(parentId)
            .stream().map(this::poToMap)
            .collect(Collectors.toList());
    }

    @Override
    public Optional<Map<String, Object>> findById(String id) {
        OaTaskCommentPO po = commentMapper.selectCommentDetail(id);
        return Optional.ofNullable(po).map(this::poToMap);
    }

    @Override
    public void insert(Map<String, Object> data) {
        OaTaskCommentPO po = mapToPO(data);
        commentMapper.insert(po);
    }

    @Override
    public void updateById(Map<String, Object> data) {
        OaTaskCommentPO po = mapToPO(data);
        commentMapper.updateById(po);
    }

    @Override
    public void deleteById(String id) {
        commentMapper.deleteById(id);
    }

    @Override
    public void incrementLike(String id) {
        OaTaskCommentPO po = commentMapper.selectCommentDetail(id);
        if (po != null && po.getLikeNum() != null) {
            commentMapper.updateLikeNum(id, po.getLikeNum() + 1);
        }
    }

    @Override
    public void decrementLike(String id) {
        OaTaskCommentPO po = commentMapper.selectCommentDetail(id);
        if (po != null && po.getLikeNum() != null && po.getLikeNum() > 0) {
            commentMapper.updateLikeNum(id, po.getLikeNum() - 1);
        }
    }

    private Map<String, Object> poToMap(OaTaskCommentPO po) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", po.getId());
        map.put("taskId", po.getTaskId());
        map.put("parentId", po.getParentId());
        map.put("userId", po.getUserId());
        map.put("userName", po.getUserName());
        map.put("userPhoto", po.getUserPhoto());
        map.put("content", po.getContent());
        map.put("atUsers", po.getAtUsers());
        map.put("likeNum", po.getLikeNum());
        map.put("taskTitle", po.getTaskTitle());
        map.put("commentType", po.getCommentType());
        map.put("comment", po.getComment());
        map.put("memo", po.getMemo());
        map.put("replyerId", po.getReplyerId());
        map.put("replyerName", po.getReplyerName());
        map.put("createBy", po.getCreateBy());
        map.put("createTime", po.getCreateTime());
        map.put("updateBy", po.getUpdateBy());
        map.put("updateTime", po.getUpdateTime());
        map.put("delFlag", po.getDelFlag());
        return map;
    }

    private OaTaskCommentPO mapToPO(Map<String, Object> data) {
        OaTaskCommentPO po = new OaTaskCommentPO();
        if (data.get("id") != null) po.setId(String.valueOf(data.get("id")));
        if (data.get("taskId") != null) po.setTaskId(String.valueOf(data.get("taskId")));
        if (data.get("parentId") != null) po.setParentId(String.valueOf(data.get("parentId")));
        if (data.get("userId") != null) po.setUserId(String.valueOf(data.get("userId")));
        po.setUserName(data.get("userName") != null ? String.valueOf(data.get("userName")) : null);
        po.setUserPhoto(data.get("userPhoto") != null ? String.valueOf(data.get("userPhoto")) : null);
        po.setContent(data.get("content") != null ? String.valueOf(data.get("content")) : null);
        po.setAtUsers(data.get("atUsers") != null ? String.valueOf(data.get("atUsers")) : null);
        if (data.get("likeNum") != null) po.setLikeNum(Integer.valueOf(String.valueOf(data.get("likeNum"))));
        po.setTaskTitle(data.get("taskTitle") != null ? String.valueOf(data.get("taskTitle")) : null);
        po.setCommentType(data.get("commentType") != null ? String.valueOf(data.get("commentType")) : null);
        po.setComment(data.get("comment") != null ? String.valueOf(data.get("comment")) : null);
        po.setMemo(data.get("memo") != null ? String.valueOf(data.get("memo")) : null);
        if (data.get("replyerId") != null) po.setReplyerId(String.valueOf(data.get("replyerId")));
        po.setReplyerName(data.get("replyerName") != null ? String.valueOf(data.get("replyerName")) : null);
        po.setCreateBy(data.get("createBy") != null ? String.valueOf(data.get("createBy")) : null);
        po.setCreateTime(data.get("createTime") != null ? (java.time.LocalDateTime) data.get("createTime") : null);
        po.setUpdateBy(data.get("updateBy") != null ? String.valueOf(data.get("updateBy")) : null);
        po.setUpdateTime(data.get("updateTime") != null ? (java.time.LocalDateTime) data.get("updateTime") : null);
        if (data.get("delFlag") != null) po.setDelFlag(String.valueOf(data.get("delFlag")));
        return po;
    }
}
