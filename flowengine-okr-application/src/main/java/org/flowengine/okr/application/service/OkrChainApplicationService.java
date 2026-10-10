package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrProjectBriefDTO;
import org.flowengine.okr.domain.gateway.OkrProjectGateway;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskGateway;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * M12 链路视图：KR → 任务 → 项目（方案 §四「本期实做，非占位」）。
 *
 * <p>20261010-chenweihua：<b>本类只读，且是整条红线上最危险的一个界面</b>。
 * 危险不在代码，在读者：把三层的进度并排摆出来，人天然会去连线——
 * 「任务 100%、项目 100%，KR 怎么才 40%」→ 结论「KR 漏更新了」→ 有人去补一次打卡。
 * 于是任务进度经由人的手变成了 KR 分数，红线就是这么失守的。
 *
 * <p><b>因此本类的设计约束是「各归各位」</b>：
 * <ul>
 *   <li>三层各自携带自己的数值与时间戳，<b>不做任何合并、加权、平均值</b>；
 *       本类刻意不提供「整体完成度」这类字段——它一旦存在就会被当 KR 进度用。</li>
 *   <li>任一层的跨域数据缺失（任务已删、项目已删、O 未挂项目）都<b>不阻断</b>整条链路，
 *       只是该层为 null 或空列表。跨域数据天然不齐，因为一个缺失就整页报错
 *       会让人以为 OKR 功能坏了，而真相只是「那个项目被删了」。</li>
 *   <li>任务与项目的 progress 只用于展示，<b>绝不写回 KR</b>。</li>
 * </ul>
 *
 * <p>方案 §二「唯一自动化：任务/项目进度在 KR 详情页纯展示（不落库）」正是指本类。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OkrChainApplicationService {

    private final FeOkrObjectiveRepository objectiveRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrTaskLinkRepository taskLinkRepository;
    private final OkrTaskGateway okrTaskGateway;
    private final OkrProjectGateway okrProjectGateway;

    /**
     * 查单个 KR 的完整链路。
     *
     * @param keyResultId KR 主键
     * @return 三层链路；任务层可能为空、项目层可能为 null
     */
    public OkrChainView chainOfKeyResult(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }
        FeOkrObjective objective = kr.getObjectiveId() == null
                ? null : objectiveRepository.selectById(kr.getObjectiveId());
        return build(kr, objective);
    }

    /**
     * 查某目标下全部 KR 的链路（目标详情页一次取回，避免每个 KR 打一次请求）。
     *
     * @param objectiveId 目标主键
     * @return 每条链路对应一个 KR
     */
    public List<OkrChainView> chainOfObjective(Long objectiveId) {
        if (objectiveId == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        FeOkrObjective objective = objectiveRepository.selectById(objectiveId);
        if (objective == null) {
            throw new ServiceException("目标不存在或已删除");
        }
        List<FeOkrKeyResult> keyResults = keyResultRepository.selectByObjectiveId(objectiveId);
        if (CollectionUtils.isEmpty(keyResults)) {
            return List.of();
        }
        // 项目只需查一次：同一目标下所有 KR 共用同一个项目（项目挂在 O 上，不在 KR 上）
        OkrProjectBriefDTO project = loadProject(objective);
        List<OkrChainView> views = new ArrayList<>(keyResults.size());
        for (FeOkrKeyResult kr : keyResults) {
            views.add(new OkrChainView(toKeyResultNode(kr), loadTasks(kr.getId()), project));
        }
        return views;
    }

    /** 组装单条链路 */
    private OkrChainView build(FeOkrKeyResult kr, FeOkrObjective objective) {
        return new OkrChainView(toKeyResultNode(kr), loadTasks(kr.getId()), loadProject(objective));
    }

    /**
     * 取任务层。
     *
     * <p>20261010-chenweihua：拿的是<b>关联行</b>的 linkType/milestoneFlag 与
     * <b>网关</b>的任务实时信息，两者缺一不可——前者是 OKR 自己的数据（谁挂的、
     * 算支撑还是算里程碑），后者是任务域的真相（做完了没、逾期没）。
     * 任务已删除时经网关拿不到，直接跳过（与 TaskLinkApplicationService 同一口径）。
     */
    private List<TaskNode> loadTasks(Long keyResultId) {
        List<FeOkrTaskLink> links = taskLinkRepository.selectByKeyResultId(keyResultId);
        if (CollectionUtils.isEmpty(links)) {
            return List.of();
        }
        List<Long> taskIds = links.stream().map(FeOkrTaskLink::getTaskId)
                .filter(Objects::nonNull).distinct().toList();
        if (taskIds.isEmpty()) {
            return List.of();
        }
        Map<Long, OkrTaskBriefDTO> briefs = okrTaskGateway.mapTaskBriefs(taskIds);
        // 关联行 → 任务信息的映射：同一任务理论上只挂一次（唯一索引保证），
        // 但用 map 而不是逐个 get，杜绝重复关联导致的重复展示
        Map<Long, FeOkrTaskLink> linkByTask = new HashMap<>();
        for (FeOkrTaskLink l : links) {
            if (l.getTaskId() != null) {
                linkByTask.putIfAbsent(l.getTaskId(), l);
            }
        }
        List<TaskNode> nodes = new ArrayList<>(linkByTask.size());
        for (Map.Entry<Long, FeOkrTaskLink> e : linkByTask.entrySet()) {
            OkrTaskBriefDTO brief = briefs.get(e.getKey());
            if (brief == null) {
                // 任务已被删除：只读视图里不展示幽灵行
                continue;
            }
            FeOkrTaskLink link = e.getValue();
            nodes.add(new TaskNode(brief.getTaskId(), brief.getTaskNo(), brief.getTitle(),
                    brief.getStatus(), brief.getStatusLabel(), brief.getProgress(),
                    Boolean.TRUE.equals(brief.getFinished()), Boolean.TRUE.equals(brief.getOverdue()),
                    link.getLinkType(), "1".equals(link.getMilestoneFlag()), brief.getOwnerId()));
        }
        // 里程碑排前面：链路视图里读者最关心的是路径节点
        nodes.sort((a, b) -> Boolean.compare(b.milestone(), a.milestone()));
        return nodes;
    }

    /**
     * 取项目层。
     *
     * <p>20261010-chenweihua：<b>项目挂在 O 上而不是 KR 上</b>（方案 §1.3：项目关系一对多、
     * 低频，故用字段；任务关系多对多、高频，故用关联表）。因此同一 O 下的所有 KR
     * 共享同一个项目。O 未挂项目、或项目已被删除，都返回 null——
     * 不编一个空壳对象，否则前端会显示一行没有名字的项目。
     */
    private OkrProjectBriefDTO loadProject(FeOkrObjective objective) {
        if (objective == null || objective.getProjectId() == null) {
            return null;
        }
        Map<Long, OkrProjectBriefDTO> map =
                okrProjectGateway.mapProjects(List.of(objective.getProjectId()));
        return map.get(objective.getProjectId());
    }

    private KeyResultNode toKeyResultNode(FeOkrKeyResult kr) {
        return new KeyResultNode(kr.getId(), kr.getObjectiveId(), kr.getTitle(),
                kr.getOwnerId(), kr.getDeptId(), kr.getProgress(),
                kr.getCurrentValue(), kr.getTargetValue(), kr.getWeight());
    }

    /**
     * 链路视图（KR → 任务 → 项目）。
     *
     * <p>20261010-chenweihua：三个字段各自独立，<b>没有任何跨层派生字段</b>。
     * 这是刻意的——见类注释。使用者（含前端）必须自己意识到三层是三种不同的东西。
     */
    public record OkrChainView(KeyResultNode keyResult,
                               List<TaskNode> tasks,
                               OkrProjectBriefDTO project) {
    }

    /**
     * 第一层：KR。
     *
     * <p>这是整条链路里<b>唯一</b>由 OKR 自己拥有的进度，只能由打卡产出。
     */
    public record KeyResultNode(Long keyResultId, Long objectiveId, String title,
                                Long ownerId, Long deptId, Integer progress,
                                java.math.BigDecimal currentValue,
                                java.math.BigDecimal targetValue,
                                java.math.BigDecimal weight) {
    }

    /**
     * 第二层：任务（跨域只读）。
     *
     * <p>20261010-chenweihua：{@code linkType} / {@code milestone} 来自 OKR 侧的关联行，
     * 其余来自任务域。两者在同一对象里但来源不同，改动时别搞混。
     */
    public record TaskNode(Long taskId, String taskNo, String title,
                           Integer status, String statusLabel, Integer progress,
                           boolean finished, boolean overdue,
                           String linkType, boolean milestone, Long ownerId) {
    }
}
