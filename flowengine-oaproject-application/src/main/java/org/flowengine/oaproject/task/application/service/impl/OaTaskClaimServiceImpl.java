package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.dto.OaTaskClaimCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskClaimVO;
import org.flowengine.oaproject.task.application.dto.OaTaskRecommendVO;
import org.flowengine.oaproject.task.application.service.OaTaskClaimService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.CollabTaskClaim;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.model.CollabTaskSkillTag;
import org.flowengine.oaproject.task.domain.repository.CollabTaskClaimStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskSkillTagStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 智能分配与抢单池服务实现（B-P3-03）
 *
 * <p>推荐算法：对任务技能要求，若全部候选（用户技能）匹配，按「命中数优先、在办负载低者优先」打分，
 * 负载取自用户在抢单池/在办任务中的活跃占用数。
 *
 */
@Service
public class OaTaskClaimServiceImpl implements OaTaskClaimService {

    private static final int STATUS_OPEN = 1;
    private static final int STATUS_CLAIMED = 0;

    private final CollabTaskClaimStorePort claimPort;
    private final CollabTaskSkillTagStorePort skillPort;
    private final CollabTaskStorePort taskPort;

    public OaTaskClaimServiceImpl(CollabTaskClaimStorePort claimPort,
                                  CollabTaskSkillTagStorePort skillPort,
                                  CollabTaskStorePort taskPort) {
        this.claimPort = claimPort;
        this.skillPort = skillPort;
        this.taskPort = taskPort;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long openPool(OaTaskClaimCreateDTO dto, Long userId) {
        if (dto.createTaskId() == null) {
            throw new MybatisPlusException("任务不能为空");
        }
        CollabTaskClaim po = claimPort.create();
        po.setTaskId(dto.createTaskId());
        po.setStatus(STATUS_OPEN);
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        claimPort.insert(po);
        // 写入任务技能要求（覆盖式）
        replaceSkill(null, dto.createTaskId(), dto.skillTags(), userId);
        return po.getId();
    }

    @Override
    public List<OaTaskClaimVO> listPool(Integer status) {
        List<CollabTaskClaim> pos = claimPort.selectList(Wrappers.<CollabTaskClaim>query()
                .eq(status != null, "status", status)
                .orderByDesc("create_time"));
        List<OaTaskClaimVO> result = new ArrayList<>();
        for (CollabTaskClaim p : pos) {
            CollabTask task = p.getTaskId() == null ? null : taskPort.selectById(p.getTaskId());
            result.add(new OaTaskClaimVO(p.getId(), p.getTaskId(),
                    task == null ? null : task.getTitle(),
                    p.getClaimerId(), p.getClaimerName(), p.getStatus(), p.getClaimTime(), p.getCreateTime()));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void claim(Long id, Long userId, String userName) {
        CollabTaskClaim po = claimPort.selectById(id);
        if (po == null || po.getStatus() == null || po.getStatus() != STATUS_OPEN) {
            throw new MybatisPlusException("该任务已被认领或池条目不存在: id=" + id);
        }
        po.setClaimerId(userId);
        po.setClaimerName(userName);
        po.setStatus(STATUS_CLAIMED);
        po.setClaimTime(LocalDateTime.now());
        claimPort.updateById(po);
    }

    @Override
    public List<OaTaskRecommendVO> recommend(Long taskId, int limit) {
        if (limit <= 0 || limit > 50) {
            limit = 10;
        }
        List<String> required = listTaskSkills(taskId);
        if (required.isEmpty()) {
            return List.of();
        }
        Set<String> reqSet = new HashSet<>(required);
        // 用户维度技能：userId -> tag 集
        List<CollabTaskSkillTag> userSkills = skillPort.selectList(
                Wrappers.<CollabTaskSkillTag>query()
                        .isNotNull("user_id"));
        Map<Long, Set<String>> userTagMap = new HashMap<>();
        for (CollabTaskSkillTag s : userSkills) {
            if (s.getUserId() == null) {
                continue;
            }
            userTagMap.computeIfAbsent(s.getUserId(), k -> new HashSet<>()).add(s.getTag());
        }
        // 负载：用户在抢单池/在办任务中被占用数
        Map<Long, Long> loadMap = loadMap();

        List<OaTaskRecommendVO> cands = new ArrayList<>();
        for (Map.Entry<Long, Set<String>> e : userTagMap.entrySet()) {
            Set<String> tags = e.getValue();
            Set<String> matched = new HashSet<>(reqSet);
            matched.retainAll(tags);
            if (matched.isEmpty()) {
                continue;
            }
            long load = loadMap.getOrDefault(e.getKey(), 0L);
            // 命中优先、负载低者优先；score 越高越靠前
            double score = matched.size() * 10.0 - load;
            cands.add(new OaTaskRecommendVO(e.getKey(), null,
                    String.join("、", matched), matched.size(), load, score));
        }
        cands.sort((a, b) -> Double.compare(b.score(), a.score()));
        return cands.stream().limit(limit).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveUserSkills(Long userId, List<String> tags) {
        replaceSkill(userId, null, tags, userId);
    }

    @Override
    public List<String> listUserSkills(Long userId) {
        return skillPort.selectList(Wrappers.<CollabTaskSkillTag>query()
                        .eq(userId != null, "user_id", userId))
                .stream().map(CollabTaskSkillTag::getTag).collect(Collectors.toList());
    }

    @Override
    public List<String> listTaskSkills(Long taskId) {
        return skillPort.selectList(Wrappers.<CollabTaskSkillTag>query()
                        .eq(taskId != null, "task_id", taskId))
                .stream().map(CollabTaskSkillTag::getTag).collect(Collectors.toList());
    }

    // ==================== 内部工具 ====================

    /** 覆盖式替换某维度（用户或任务）的技能标签。 */
    private void replaceSkill(Long userId, Long taskId, List<String> tags, Long operator) {
        if (userId != null) {
            skillPort.delete(Wrappers.<CollabTaskSkillTag>query()
                    .eq("user_id", userId));
        }
        if (taskId != null) {
            skillPort.delete(Wrappers.<CollabTaskSkillTag>query()
                    .eq("task_id", taskId));
        }
        if (tags == null || tags.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (String tag : tags) {
            if (tag == null || tag.isBlank()) {
                continue;
            }
            CollabTaskSkillTag s = skillPort.create();
            s.setUserId(userId);
            s.setTaskId(taskId);
            s.setTag(tag.trim());
            s.setCreateBy(operator);
            s.setCreateTime(now);
            skillPort.insert(s);
        }
    }

    /** 计算每个用户当前活跃占用数（参加抢单池已领取 + 在办/待办任务负责人）。 */
    private Map<Long, Long> loadMap() {
        Map<Long, Long> load = new HashMap<>();
        List<CollabTaskClaim> claimed = claimPort.selectList(Wrappers.<CollabTaskClaim>query()
                .eq("status", STATUS_CLAIMED)
                .isNotNull("claimer_id"));
        for (CollabTaskClaim c : claimed) {
            load.merge(c.getClaimerId(), 1L, Long::sum);
        }
        List<CollabTask> tasks = taskPort.selectList(null);
        for (CollabTask t : tasks) {
            Integer st = t.getStatus();
            // 仅统计在办/待办/待提交/待验收等活跃态，已完成/取消/结束不计负载
            if (t.getOwnerId() != null && st != null
                    && (st == OaTaskStatus.PENDING || st == OaTaskStatus.IN_PROGRESS
                    || st == OaTaskStatus.SUBMITTED || st == OaTaskStatus.ACCEPTING)) {
                load.merge(t.getOwnerId(), 1L, Long::sum);
            }
        }
        return load;
    }
}