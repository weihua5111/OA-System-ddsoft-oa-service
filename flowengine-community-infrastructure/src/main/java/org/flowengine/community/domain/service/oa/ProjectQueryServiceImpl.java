package org.flowengine.community.domain.service.oa;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.infrastructure.oa.mapper.*;
import org.flowengine.community.infrastructure.oa.persistence.*;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OA项目辅助实体查询服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectQueryServiceImpl implements ProjectQueryService {

    private final FeOaProjectStageMapper stageMapper;
    private final FeOaProjectTaskMapper taskMapper;
    private final FeOaProjectMilestoneMapper milestoneMapper;
    private final FeOaProjectLikeMapper likeMapper;

    @Override
    public List<Map<String, Object>> findStagesByProjectId(String projectId) {
        return stageMapper.selectByProjectId(projectId).stream()
            .map(this::toStageMap).toList();
    }

    @Override
    public List<Map<String, Object>> findTasksByMilestoneId(String milestoneId) {
        return taskMapper.selectByMilestoneId(milestoneId).stream()
            .map(this::toTaskMap).toList();
    }

    @Override
    public List<Map<String, Object>> findTasksByProjectId(String projectId) {
        return taskMapper.selectByProjectId(projectId).stream()
            .map(this::toTaskMap).toList();
    }

    @Override
    public List<Map<String, Object>> findMilestonesByProjectId(String projectId) {
        return milestoneMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FeOaProjectMilestonePO>()
                .eq(FeOaProjectMilestonePO::getProjectId, projectId)
                .eq(FeOaProjectMilestonePO::getDelFlag, "0")).stream()
            .map(this::toMilestoneMap).toList();
    }

    @Override
    public Map<String, Object> findLatestMilestone(String projectId) {
        return milestoneMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FeOaProjectMilestonePO>()
                .eq(FeOaProjectMilestonePO::getProjectId, projectId)
                .eq(FeOaProjectMilestonePO::getDelFlag, "0")
                .orderByDesc(FeOaProjectMilestonePO::getCreateTime)
                .last("LIMIT 1")).stream().findFirst()
            .map(this::toMilestoneMap).orElse(null);
    }

    @Override
    public boolean isProjectLikedByUser(String projectId, String userId) {
        return likeMapper.countByProjectIdAndUserId(projectId, userId) > 0;
    }

    private Map<String, Object> toStageMap(FeOaProjectStagePO po) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", po.getId());
        m.put("projectId", po.getProjectId());
        m.put("parentStageId", po.getParentStageId());
        m.put("stageName", po.getStageName());
        m.put("description", po.getDescription());
        m.put("managerId", po.getManagerId());
        m.put("managerName", po.getManagerName());
        m.put("workHour", po.getWorkHour());
        m.put("startDate", po.getStartDate());
        m.put("endDate", po.getEndDate());
        m.put("progress", po.getProgress());
        m.put("sort", po.getSort());
        m.put("status", po.getStatus());
        m.put("createBy", po.getCreateBy());
        m.put("createTime", po.getCreateTime());
        m.put("updateBy", po.getUpdateBy());
        m.put("updateTime", po.getUpdateTime());
        m.put("delFlag", po.getDelFlag());
        return m;
    }

    private Map<String, Object> toTaskMap(FeOaProjectTaskPO po) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", po.getId());
        m.put("projectId", po.getProjectId());
        m.put("milestoneId", po.getMilestoneId());
        m.put("taskTitle", po.getTaskTitle());
        m.put("stageId", po.getStageId());
        return m;
    }

    private Map<String, Object> toMilestoneMap(FeOaProjectMilestonePO po) {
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