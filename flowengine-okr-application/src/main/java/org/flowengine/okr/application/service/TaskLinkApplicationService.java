package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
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
        // 标题快照仅用于失败定位，不落库（见下方说明）
        link.setTaskTitleSnapshot(resolveTitle(link.getTaskId()));

        // 经网关确认任务存在。网关对不存在的 id 不返回 entry（而非返回 null 值），故用 containsKey 判定
        Map<Long, OkrTaskBriefDTO> briefs = okrTaskGateway.mapTaskBriefs(List.of(link.getTaskId()));
        if (!briefs.containsKey(link.getTaskId())) {
            throw new ServiceException("任务不存在或已删除：" + link.getTaskId());
        }

        FeOkrTaskLink exist = taskLinkRepository.selectByKrAndTask(link.getKeyResultId(), link.getTaskId());
        if (exist != null) {
            throw new ServiceException("该任务已关联到此关键结果");
        }
        log.info("挂载任务：kr={}, task={}, 标题={}", link.getKeyResultId(), link.getTaskId(),
                link.getTaskTitleSnapshot());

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

    /**
     * 一键拆解：把 KR 拆成若干任务，建在任务域并自动挂回本 KR。
     *
     * <p>20261010-chenweihua：这是 M11 中<b>唯一一处 OKR 向任务域写入</b>的能力，
     * 跨域风险最集中，因此三条约束都写死在这里：
     *
     * <p><b>① 先校验、后写盘。</b>标题为空这类错误必须在调任务域之前全部拦掉。
     * 若先建了前两个任务、第三个才发现标题为空，事务虽能回滚，但任务域可能已经
     * 生成了任务编号/触发了通知——那些是回滚不掉的。能白嫖的校验就白嫖。
     *
     * <p><b>② 建完必须回挂。</b>不回挂的话「一键拆解」只是换了个地方建任务，
     * 用户还得手动挂一遍，功能等于没做。回挂沿用 {@link #link}，
     * 从而自动继承 KR 的目标与周期，并复用同一套重复校验。
     *
     * <p><b>③ 拆解不得改 KR。</b>任务建出来只是「为达成 KR 而做的工作」，
     * 不是「KR 的达成」。本方法从头到尾不碰 fe_okr_key_result。
     *
     * <p>整批失败（同一事务）是刻意的：部分成功会让用户面对半截数据，
     * 且不知道该删掉已建的那几个还是补齐剩下的。
     *
     * @param keyResultId 目标 KR
     * @param cmds        建任务命令；按顺序对应返回的关联 id
     * @return 新建关联行的主键列表，顺序与 cmds 一致
     */
    @Transactional(rollbackFor = Exception.class)
    public List<Long> decompose(Long keyResultId, List<OkrTaskCreateCmd> cmds) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        if (CollectionUtils.isEmpty(cmds)) {
            throw new ServiceException("请至少填写一个待拆解的任务");
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }
        // 先做完整校验，再动任务域（见方法注释 ①）
        for (int i = 0; i < cmds.size(); i++) {
            OkrTaskCreateCmd cmd = cmds.get(i);
            if (cmd == null || !StringUtils.hasText(cmd.getTitle())) {
                throw new ServiceException("第 " + (i + 1) + " 个任务的标题不能为空");
            }
        }
        // 拆解出的任务默认归属 KR 的负责人与部门：它们是「谁对这个 KR 负责」的体现，
        // 让前端逐条传等于把归属口径交给页面，多个页面必然填得不一样
        for (OkrTaskCreateCmd cmd : cmds) {
            if (cmd.getOwnerId() == null) {
                cmd.setOwnerId(kr.getOwnerId());
            }
            if (cmd.getDeptId() == null) {
                cmd.setDeptId(kr.getDeptId());
            }
        }

        Map<Integer, Long> created = okrTaskGateway.createTasksBatch(cmds);
        List<Long> linkIds = new ArrayList<>(cmds.size());
        for (int i = 0; i < cmds.size(); i++) {
            Long taskId = created.get(i);
            if (taskId == null) {
                // 任务域没回传 id 说明建失败了。这里必须显式炸掉而不是 continue——
                // continue 会让用户看到「拆解成功」却少挂一个任务，且没有任何线索
                throw new ServiceException("任务创建失败，未返回任务 id：第 " + (i + 1) + " 个");
            }
            linkIds.add(linkInternal(keyResultId, taskId, kr, cmds.get(i).getTitle()));
        }
        log.info("一键拆解完成：kr={}, 任务数={}", keyResultId, linkIds.size());
        return linkIds;
    }

    /**
     * 内部挂载：已知任务刚由本方法在同一事务内创建，跳过网关存在性校验。
     *
     * <p>20261010-chenweihua：<b>这里必须绕开 {@link #link} 的网关校验，不是偷懒</b>。
     * 任务刚 insert 进任务域，缓存/读写分离都可能让随后的一次查询查不到它，
     * 于是「创建成功 → 马上挂载 → 报『任务不存在』」，一键拆解会稳定失败。
     * 既然 id 是任务域刚刚亲口返回的，它就是存在的——校验只会带来假阴性。
     *
     * <p>其余处理与 {@link #link} 完全一致：归属继承 KR + 重复校验，
     * 保证走这条路建出来的关联行与手动挂载的形状一模一样。
     */
    private Long linkInternal(Long keyResultId, Long taskId, FeOkrKeyResult kr, String title) {
        FeOkrTaskLink exist = taskLinkRepository.selectByKrAndTask(keyResultId, taskId);
        if (exist != null) {
            // 同一次拆解里出现重复任务（用户填了两行一样的标题）时，任务域会建出两个任务，
            // 不该因为重名就整批失败——只跳过重复的挂载
            log.warn("拆解出的任务已关联，跳过：kr={}, task={}", keyResultId, taskId);
            return exist.getId();
        }
        FeOkrTaskLink link = new FeOkrTaskLink()
                .setKeyResultId(keyResultId)
                .setTaskId(taskId)
                .setObjectiveId(kr.getObjectiveId())
                .setCycleId(kr.getCycleId())
                .setLinkType("support")
                .setMilestoneFlag("0")
                .setDelFlag("0");
        link.setTaskTitleSnapshot(title);
        return taskLinkRepository.insert(link);
    }

    /**
     * 防误判联动提示（方案 §二「联动只提示，绝不自动改分」）。
     *
     * <p>20261010-chenweihua：<b>本方法是红线唯一允许的自动化形态</b>。
     * 方案 §二给的三条规则在这里落地为<b>纯推导</b>——只读、只算、只给文案，
     * 不写 fe_okr_task_link、不写 fe_okr_key_result、不写 fe_okr_checkin。
     *
     * <p><b>为什么文案必须在后端生成，而不是把 [总数,已完成] 丢给前端自己拼</b>：
     * 前端拼句子意味着「什么算完成」「何时该催打卡」这两条口径要在每个页面各写一遍，
     * 而它们正是红线本身。文案一旦分散到前端，某天就会出现某个页面写着
     * 「任务已完成，KR 达成」——而这是本项目唯一的、不可接受的错误表述。
     *
     * <p>三条规则的判定口径：
     * <ul>
     *   <li><b>全部完成</b>：完成数 == 总数 且总数 &gt; 0。刻意要求总数非空——
     *       没有任何关联任务时若也提示「请更新指标值」，等于每个 KR 都常驻一条无用提示。</li>
     *   <li><b>部分完成不提示</b>：每完成一个任务就催一次打卡会让人麻木，
     *       提示的价值在于「所有铺垫都做完了，该看指标了」这个时刻。</li>
     *   <li><b>逾期</b>：进入风险信号但<b>不</b>催更新指标。逾期说明事情没按计划走，
     *       此时该做的是暴露风险而不是催人打卡报数——催打卡会把风险掩盖成一个进度数字。</li>
     * </ul>
     *
     * @param keyResultId KR 主键
     * @return 提示对象；无关联任务时返回中性提示（非 null）
     */
    public LinkSuggestion suggest(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        // 复用 listTaskBriefs：它已经负责「已删除任务直接跳过」的口径，这里不再重复一遍
        List<OkrTaskBriefDTO> briefs = listTaskBriefs(keyResultId);
        int total = briefs.size();
        if (total == 0) {
            return new LinkSuggestion(0, 0, 0, false, false,
                    "尚未关联任务，可考虑把支撑本关键结果的工作拆成任务");
        }
        int finished = 0;
        int overdue = 0;
        for (OkrTaskBriefDTO b : briefs) {
            if (Boolean.TRUE.equals(b.getFinished())) {
                finished++;
            }
            if (Boolean.TRUE.equals(b.getOverdue())) {
                overdue++;
            }
        }
        boolean allFinished = finished == total;
        // 逾期只看「尚未完成且逾期」的，全完成时 overdue 必然为 0（网关已保证已终结任务不计逾期）
        boolean risk = overdue > 0;

        return new LinkSuggestion(total, finished, overdue, allFinished, risk,
                buildMessage(total, finished, overdue, allFinished, risk));
    }

    /**
     * 经网关取任务标题，取不到返回 null。
     *
     * <p>20261010-chenweihua：标题<b>只用于日志与失败定位，不落库</b>。
     * 落库会形成一个不受任务域维护的冗余字段（任务改名后两边不一致），
     * 与「OKR 对任务只读」的边界直接冲突。需要标题时经网关实时取。
     */
    private String resolveTitle(Long taskId) {
        Map<Long, OkrTaskBriefDTO> briefs = okrTaskGateway.mapTaskBriefs(List.of(taskId));
        OkrTaskBriefDTO brief = briefs.get(taskId);
        return brief == null ? null : brief.getTitle();
    }

    /**
     * 生成提示文案。
     *
     * <p>20261010-chenweihua：措辞刻意区分「任务的事实」与「KR 的结论」。
     * 「3 个关联任务已完成」陈述的是任务域的事实；「请更新当前指标值」是请求人的动作；
     * 两者之间没有「所以 KR 达成了」这一步——这一步只能由人打卡来完成。
     */
    private String buildMessage(int total, int finished, int overdue,
                                boolean allFinished, boolean risk) {
        StringBuilder sb = new StringBuilder();
        sb.append("关联任务 ").append(finished).append('/').append(total).append(" 已完成");
        if (allFinished) {
            sb.append("，请更新当前指标值");
        } else if (risk) {
            sb.append("，其中 ").append(overdue).append(" 个已逾期，存在风险");
        }
        return sb.toString();
    }

    /**
     * 联动提示（只读信号）。
     *
     * <p>20261010-chenweihua：字段名刻意避开 progress / rate / 达成率。
     * 只要出现「率」，就会有人把它当作 KR 的进度填进去——本类的整个存在意义就是阻止这件事。
     *
     * @param totalCount    关联任务总数
     * @param finishedCount 已完成任务数（仅任务域 status=6 计入）
     * @param overdueCount  逾期任务数
     * @param suggestUpdate 是否建议更新指标值（关联任务全部完成时为 true）
     * @param risk          是否进入风险信号（存在逾期任务时为 true）
     * @param message       面向用户的提示文案，由后端统一生成以保证口径一致
     */
    public record LinkSuggestion(int totalCount, int finishedCount, int overdueCount,
                                 boolean suggestUpdate, boolean risk, String message) {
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
