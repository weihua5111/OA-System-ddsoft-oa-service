package org.flowengine.community.domain.service.oa;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.infrastructure.oa.mapper.*;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OA项目辅助实体命令服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectCommandServiceImpl implements ProjectCommandService {

    private final FeOaProjectStageMapper stageMapper;
    private final FeOaProjectCommentMapper commentMapper;
    private final FeOaProjectLikeMapper likeMapper;
    private final FeOaProjectMilestoneMapper milestoneMapper;
    private final FeOaProjectTaskMapper taskMapper;

    @Override
    public void saveStage(Map<String, Object> stage) {
        var po = new org.flowengine.community.infrastructure.oa.persistence.FeOaProjectStagePO();
        po.setId((String) stage.get("id"));
        po.setProjectId((String) stage.get("projectId"));
        po.setParentStageId((String) stage.get("parentStageId"));
        po.setStageName((String) stage.get("stageName"));
        po.setDescription((String) stage.get("description"));
        po.setManagerId((String) stage.get("managerId"));
        po.setManagerName((String) stage.get("managerName"));
        po.setWorkHour((java.math.BigDecimal) stage.get("workHour"));
        po.setStartDate((java.time.LocalDateTime) stage.get("startDate"));
        po.setEndDate((java.time.LocalDateTime) stage.get("endDate"));
        po.setProgress((Integer) stage.get("progress"));
        po.setSort((Integer) stage.get("sort"));
        po.setCreateBy((String) stage.get("createBy"));
        po.setCreateTime((java.time.LocalDateTime) stage.get("createTime"));
        po.setUpdateBy((String) stage.get("updateBy"));
        po.setUpdateTime((java.time.LocalDateTime) stage.get("updateTime"));
        po.setDelFlag((String) stage.get("delFlag"));
        stageMapper.insert(po);
    }

    @Override
    public void deleteStagesByProjectId(String projectId) {
        stageMapper.deleteByProjectId(projectId);
    }

    @Override
    public void saveComment(Map<String, Object> comment) {
        var po = new org.flowengine.community.infrastructure.oa.persistence.FeOaProjectCommentPO();
        po.setId((String) comment.get("id"));
        po.setProjectId((String) comment.get("projectId"));
        po.setStageId((String) comment.get("stageId"));
        po.setParentId((String) comment.get("parentId"));
        po.setUserId((String) comment.get("userId"));
        po.setUserName((String) comment.get("userName"));
        po.setUserPhoto((String) comment.get("userPhoto"));
        po.setContent((String) comment.get("content"));
        po.setCommentType((String) comment.get("commentType"));
        po.setProjectType((String) comment.get("projectType"));
        po.setAtUsers((String) comment.get("atUsers"));
        po.setLikeCount((Integer) comment.get("likeCount"));
        po.setCreateBy((String) comment.get("createBy"));
        po.setCreateTime((java.time.LocalDateTime) comment.get("createTime"));
        po.setUpdateBy((String) comment.get("updateBy"));
        po.setUpdateTime((java.time.LocalDateTime) comment.get("updateTime"));
        po.setDelFlag((String) comment.get("delFlag"));
        commentMapper.insert(po);
    }

    @Override
    public List<Map<String, Object>> findCommentsByProjectId(String projectId) {
        return commentMapper.selectByProjectId(projectId).stream()
            .map(this::toCommentMap).toList();
    }

    @Override
    public void saveLike(Map<String, Object> like) {
        var po = new org.flowengine.community.infrastructure.oa.persistence.FeOaProjectLikePO();
        po.setId((String) like.get("id"));
        po.setProjectId((String) like.get("projectId"));
        po.setUserId((String) like.get("userId"));
        po.setUserName((String) like.get("userName"));
        po.setCreateTime((java.time.LocalDateTime) like.get("createTime"));
        likeMapper.insert(po);
    }

    @Override
    public boolean hasUserLiked(String projectId, String userId) {
        return likeMapper.countByProjectIdAndUserId(projectId, userId) > 0;
    }

    @Override
    public void deleteLikeByProjectIdAndUserId(String projectId, String userId) {
        likeMapper.deleteByProjectIdAndUserId(projectId, userId);
    }

    @Override
    public List<Map<String, Object>> findMilestonesByProjectId(String projectId) {
        return milestoneMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMilestonePO>()
                .eq(org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMilestonePO::getProjectId, projectId)
                .eq(org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMilestonePO::getDelFlag, "0")).stream()
            .map(this::toMilestoneMap).toList();
    }

    @Override
    public void deleteTasksByProjectId(String projectId) {
        taskMapper.deleteByProjectId(projectId);
    }

    private Map<String, Object> toCommentMap(org.flowengine.community.infrastructure.oa.persistence.FeOaProjectCommentPO po) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", po.getId());
        m.put("projectId", po.getProjectId());
        m.put("stageId", po.getStageId());
        m.put("parentId", po.getParentId());
        m.put("userId", po.getUserId());
        m.put("userName", po.getUserName());
        m.put("userPhoto", po.getUserPhoto());
        m.put("content", po.getContent());
        m.put("commentType", po.getCommentType());
        m.put("projectType", po.getProjectType());
        m.put("atUsers", po.getAtUsers());
        m.put("likeCount", po.getLikeCount());
        m.put("createTime", po.getCreateTime() != null ? po.getCreateTime().toString() : null);
        return m;
    }

    private Map<String, Object> toMilestoneMap(org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMilestonePO po) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", po.getId());
        m.put("projectId", po.getProjectId());
        m.put("milestoneName", po.getMilestoneName());
        m.put("description", po.getDescription());
        m.put("planDate", po.getPlanDate());
        m.put("actualDate", po.getActualDate());
        m.put("status", po.getStatus());
        m.put("progress", po.getProgress());
        m.put("sort", po.getSort());
        return m;
    }
}