package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskGateway;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 任务关联应用服务（方案 §4 M9，8 项：挂载任务、里程碑标记、解绑、
 * 完成状态只读同步、进度不回流、关联展示、批量挂载、关联校验）。
 *
 * <p>20261010-chenweihua：<b>本类是红线最高危的位置</b>。
 * 方案 §1.1 把「任务完成 ≠ KR 达成」列为头号红线，而 M9 恰恰是唯一
 * 「表面上看起来可以把任务完成度接到 KR 上」的地方。历史上这类系统翻车的方式完全一致：
 * 先是「为了看板好看，把任务完成率同步成 KR 进度」，然后 KR 就失去了独立口径，
 * 最后没有人知道 KR 的数字到底代表什么。
 *
 * <p><b>因此本类刻意没有「同步进度」这个能力</b>。挂载/解绑只写 fe_okr_task_link，
 * 展示时经 {@link OkrTaskGateway} 只读补全任务信息。任务完成情况作为<b>信号</b>呈现给
 * 使用者（例如「3 个关联任务已完成，KR 进度 40%」），让<b>人</b>去判断是否需要打卡更新 KR。
 *
 * <p>若未来确实需要自动化，正确做法是新增一条显式的、可审计的「依任务完成情况建议打卡」
 * 流程，而不是在这里偷偷写 currentValue。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskLinkApplicationService {

    private final FeOkrTaskLinkRepository taskLinkRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final OkrTaskGateway okrTaskGateway;

    /**
     * 挂载任务到 KR。
     *
     * <p>20261010-chenweihua：经网关校验任务存在——不校验的话可以挂上一个不存在的 taskId，
     * 展示时被静默跳过，用户以为挂上了其实没有，排查成本极高。
     *
     * <p>重复关联在库层靠唯一索引兜底（uk_okr_link_kr_task），此处提前判一次是为了
     * 给出可读的中文错误，而不是把唯一约束冲突的原生异常抛给前端。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long link(FeOkrTaskLink link) {
        if (link == null) {
            throw new ServiceException("任务关联信息不能为空");
        }
        if (link.getKeyResultId() == null) {
            throw new ServiceException("任务关联必须指定关键结果");
        }
        if (link.getTaskId() == null) {
            throw new ServiceException("任务关联必须指定任务");
        }

        FeOkrKeyResult kr = keyResultRepository.selectById(link.getKeyResultId());
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }

        // 经网关确认任务存在。网关对不存在的 id 不返回 entry（而非返回 null 值），故用 containsKey 判定
        Map<Long, OkrTaskBriefDTO> briefs = okrTaskGateway.mapTaskBriefs(List.of(link.getTaskId()));
        if (!briefs.containsKey(link.getTaskId())) {
            throw new ServiceException("任务不存在或已删除：" + link.getTaskId());
        }

        FeOkrTaskLink exist = taskLinkRepository.selectByKrAndTask(link.getKeyResultId(), link.getTaskId());
        if (exist != null) {
            throw new ServiceException("该任务已关联到此关键结果");
        }

        // 继承 KR 的归属，不接受调用方传入——否则关联行会挂在别的 O/周期下，统计漏掉
        link.setObjectiveId(kr.getObjectiveId());
        link.setCycleId(kr.getCycleId());
        if (!StringUtils.hasText(link.getLinkType())) {
            link.setLinkType("support");
        }
        if (!StringUtils.hasText(link.getMilestoneFlag())) {
            link.setMilestoneFlag("0");
        }
        link.setDelFlag("0");
        return taskLinkRepository.insert(link);
    }

    /**
     * 批量挂载任务（一键挂载 / 一键拆解后的回挂）。
     *
     * <p>20261010-chenweihua：逐个 link 而不是批量 insert，是为了让「第 3 个任务已关联」
     * 这类错误能定位到具体是哪一条。整批失败（事务回滚）是刻意的——
     * 部分成功会让用户无从判断到底挂上了哪几个。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<Long> linkBatch(Long keyResultId, Collection<Long> taskIds) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        if (CollectionUtils.isEmpty(taskIds)) {
            throw new ServiceException("请至少选择一个任务");
        }
        List<Long> ids = new ArrayList<>(taskIds.size());
        for (Long taskId : taskIds) {
            ids.add(link(new FeOkrTaskLink().setKeyResultId(keyResultId).setTaskId(taskId)));
        }
        return ids;
    }

    /**
     * 解绑任务。
     *
     * <p>20261010-chenweihua：只删关联行，<b>不删除任务</b>。
     * 「解绑」是 OKR 不再引用这个任务，任务归任务域所有，OKR 无权替它做删除决定。
     */
    @Transactional(rollbackFor = Exception.class)
    public void unlink(Long keyResultId, Long taskId) {
        if (keyResultId == null || taskId == null) {
            throw new ServiceException("解绑必须指定关键结果与任务");
        }
        FeOkrTaskLink exist = taskLinkRepository.selectByKrAndTask(keyResultId, taskId);
        if (exist == null) {
            throw new ServiceException("该任务未关联到此关键结果，无法解绑");
        }
        taskLinkRepository.deleteByKrAndTask(keyResultId, taskId);
    }

    /**
     * 查某 KR 关联任务的只读视图（含完成状态信号）。
     *
     * <p>20261010-chenweihua：已删除的任务直接跳过——返回带 null 的条目会让前端
     * 每个渲染点都要判空，而任务被删是常态。跳过是更省事也更不容易出错的契约。
     */
    public List<OkrTaskBriefDTO> listTaskBriefs(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        List<FeOkrTaskLink> links = taskLinkRepository.selectByKeyResultId(keyResultId);
        if (CollectionUtils.isEmpty(links)) {
            return List.of();
        }
        List<Long> taskIds = links.stream().map(FeOkrTaskLink::getTaskId).distinct().toList();
        Map<Long, OkrTaskBriefDTO> briefs = okrTaskGateway.mapTaskBriefs(taskIds);
        return links.stream()
                .map(link -> briefs.get(link.getTaskId()))
                .filter(java.util.Objects::nonNull)
                .sorted(Comparator.comparing(OkrTaskBriefDTO::getTaskId))
                .toList();
    }

    /**
     * 关联任务的完成情况统计（只读信号，供看板显示）。
     *
     * <p>20261010-chenweihua：返回的 pair 是 {@code [总数, 已完成数]}。
     * 刻意不叫「进度」——一旦命名成 progress，就会有人把它填进 KR 的进度字段。
     *
     * @return 数组，下标 0 为关联任务总数，下标 1 为已完成数
     */
    public int[] countTaskSignal(Long keyResultId) {
        List<OkrTaskBriefDTO> briefs = listTaskBriefs(keyResultId);
        long finished = briefs.stream().filter(b -> Boolean.TRUE.equals(b.getFinished())).count();
        return new int[]{briefs.size(), (int) finished};
    }

    /** 查某任务的关联 KR（任务侧反向查看「这个任务为哪个 OKR 服务」） */
    public List<FeOkrTaskLink> listByTask(Long taskId) {
        if (taskId == null) {
            throw new ServiceException("任务 id 不能为空");
        }
        return taskLinkRepository.selectByTaskId(taskId);
    }

    /** 查某周期的全部关联（报表用） */
    public List<FeOkrTaskLink> listByCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        return taskLinkRepository.selectByCycleId(cycleId);
    }
}
