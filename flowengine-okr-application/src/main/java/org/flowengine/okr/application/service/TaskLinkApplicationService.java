package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrPlan;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.flowengine.okr.domain.gateway.OkrTaskGateway;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrPlanRepository;
import org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.application.support.OkrKeyResultVisibility;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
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
    private final org.flowengine.okr.domain.repository.FeOkrObjectiveRepository objectiveRepository;
    private final org.flowengine.okr.application.support.OkrDataScopeResolver dataScopeResolver;
    /**
     * 计划仓储，仅用于校验关联行的 plan_id 归属。
     * 开发时间：2026-11-10 作者：chenweihua —— 刻意放在字段列表末尾，
     * 让既有构造点只需追加一个实参（单测里大量手写 new 本类）。
     */
    private final FeOkrPlanRepository planRepository;

    /**
     * 目标应用服务：KR 可见性要先问「所属目标按六档可不可读」。
     * 开发时间：2026-11-10 作者：chenweihua（审计 C10 延伸）—— 加在字段列表末尾，
     * 手写构造点只需追加一个实参；目标服务不反向依赖本类，不会成环。
     */
    private final ObjectiveApplicationService objectiveApplicationService;

    /**
     * 断言计划确实挂在指定的 KR 下，否则抛异常。
     *
     * <p>20261110-chenweihua：plan_id 是关联行上的新列，前端一旦把别的 KR 的计划 id 传过来，
     * 这条任务就会出现在另一棵计划树的分支里——而 KR 层统计（按 kr_id 聚合）永远看不到它，
     * 表现为「任务明明存在却哪儿都不显示」，排查代价极高。归属只能在写入前一次判死。
     */
    private void assertPlanBelongsToKr(Long planId, Long keyResultId) {
        FeOkrPlan plan = planRepository.findById(planId);
        if (plan == null) {
            throw new ServiceException("计划不存在或已删除");
        }
        if (!plan.getKrId().equals(keyResultId)) {
            throw new ServiceException("计划不属于该关键结果，请重新选择");
        }
    }

    /**
     * 断言某 KR 在当前可见范围内，否则抛异常。
     *
     * <p>20261010-chenweihua（M10 接线）：本类的所有展示方法都围绕某个 KR 展开，
     * 而「某个 KR 关联了哪些任务」本身就带业务含义——任务标题往往直接写出
     * 项目代号、客户名、内部代号。因此本类是必须收窄的一处。
     *
     * <p>判定规则与 {@code KeyResultApplicationService.detail} 字面一致：
     * KR 自身部门优先，为空回退到所属目标，公开墙目标下的 KR 对全公司可见。
     */
    private void assertKeyResultReadable(Long keyResultId) {
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (!isKeyResultReadable(scope, keyResultId)) {
            throw new ServiceException("无权访问该关键结果的关联任务：超出你的数据可见范围");
        }
    }

    private boolean isKeyResultReadable(OkrDataScopeApplier scope, Long keyResultId) {
        FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
        if (kr == null) {
            return false;
        }
        FeOkrObjective parent = kr.getObjectiveId() == null
                ? null : objectiveRepository.selectById(kr.getObjectiveId());
        // 20261110-chenweihua（审计 C10 延伸）：判据与打卡 / 计划 / KR 详情共用
        // {@link OkrKeyResultVisibility} 这一份 —— 所属目标按六档可读，或 KR 自身部门/负责人兜底。
        // 旧写法在这里只认「目标公开墙 + 部门 + 负责人」，六档的 company / specified 两档不生效，
        // 于是执行清单里看得见这条 KR，点详情 403、给它挂任务也被拒。
        return OkrKeyResultVisibility.readable(kr, parent,
                o -> objectiveApplicationService.readable(o, scope), scope);
    }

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
        // 20261110-chenweihua：plan_id 可空（老口径「任务只挂 KR」），但一旦给了就必须同属这个 KR
        if (link.getPlanId() != null) {
            assertPlanBelongsToKr(link.getPlanId(), link.getKeyResultId());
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
        // M10 接线：任务标题/负责人直接暴露业务内容，入口先挡一次
        assertKeyResultReadable(keyResultId);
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
        return decompose(keyResultId, null, cmds);
    }

    /**
     * 一键拆解并落到指定计划下（20261110-chenweihua）。
     *
     * <p>planId 为空即老口径「任务只挂 KR」。它是这次五级结构里唯一让关联行
     * 有意义分组的字段：没有它，「每个计划要有具体的支撑任务」只能靠前端自己在内存里分组。
     *
     * @param planId 所属计划，必须与 keyResultId 同属一个 KR
     */
    @Transactional(rollbackFor = Exception.class)
    public List<Long> decompose(Long keyResultId, Long planId, List<OkrTaskCreateCmd> cmds) {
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
        if (planId != null) {
            assertPlanBelongsToKr(planId, keyResultId);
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
            linkIds.add(linkInternal(keyResultId, planId, taskId, kr, cmds.get(i).getTitle()));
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
    private Long linkInternal(Long keyResultId, Long planId, Long taskId, FeOkrKeyResult kr, String title) {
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
                .setPlanId(planId)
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
     * 挂载任务，并校验任务与 KR 属于同一周期（M11「周期任务」）。
     *
     * <p>20261010-chenweihua：与 {@link #link} 的区别只有一条——多了周期一致性校验，
     * 因此把校验放在调 link 之前，写盘逻辑完全复用。
     *
     * <p><b>为什么必须校验周期</b>：KR 从属于某周期，而任务在任务域里也归属某个周期
     * （或干脆没有周期概念）。把 A 周期的任务挂到 B 周期的 KR 上，会产生两个后果：
     * ① B 周期的统计里凭空多出一项本不属于它的工作量；
     * ② 双向跳转会把用户带到一个在当前周期视图里根本看不到的任务，看起来像链接坏了。
     *
     * <p><b>taskCycleId 为 null 时放行</b>：任务域不保证每个任务都有周期。
     * 因「对方没有这个概念」而拒绝挂载，会让不做周期管理的团队完全用不了这个功能。
     * 缺失不等于冲突——只有明确不一致才是冲突。
     *
     * @param keyResultId  KR 主键
     * @param taskId       任务主键
     * @param taskCycleId  任务所属周期；null 表示任务域未提供，放行
     * @return 新建关联行主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long linkWithCycleCheck(Long keyResultId, Long taskId, Long taskCycleId) {
        if (keyResultId == null || taskId == null) {
            throw new ServiceException("挂载必须指定关键结果与任务");
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }
        if (taskCycleId != null && kr.getCycleId() != null
                && !taskCycleId.equals(kr.getCycleId())) {
            throw new ServiceException("任务所属周期与关键结果不一致，不可跨周期挂载");
        }
        return link(new FeOkrTaskLink().setKeyResultId(keyResultId).setTaskId(taskId));
    }

    /**
     * 关联画像（M11 支撑度 / 里程碑型 / 逾期联动）。
     *
     * <p>20261010-chenweihua：本方法与 {@link #suggest} 是同一个东西的两个粒度：
     * suggest 回答「现在该做什么」，profile 回答「这个 KR 的关联结构长什么样」。
     * 两者都<b>只读</b>，且都刻意不产出任何比例字段——见 {@link LinkProfile} 的说明。
     *
     * @param keyResultId KR 主键
     * @return 画像；无关联任务时各项均为 0
     */
    public LinkProfile profile(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        // M10 接线：profile 直接读关联行（不经 listTaskBriefs），因此必须自己挡一次
        assertKeyResultReadable(keyResultId);
        List<FeOkrTaskLink> links = taskLinkRepository.selectByKeyResultId(keyResultId);
        if (CollectionUtils.isEmpty(links)) {
            return LinkProfile.empty();
        }
        // 关联行上的 linkType / milestoneFlag 是 OKR 侧自己的数据，权威来源就是关联行本身，
        // 不必经网关——网关只提供任务域的信息（完成/逾期）
        Map<Long, String> linkTypeByTask = new HashMap<>();
        Map<Long, String> milestoneByTask = new HashMap<>();
        for (FeOkrTaskLink l : links) {
            if (l.getTaskId() == null) {
                continue;
            }
            linkTypeByTask.put(l.getTaskId(), l.getLinkType());
            milestoneByTask.put(l.getTaskId(), l.getMilestoneFlag());
        }
        List<Long> taskIds = linkTypeByTask.keySet().stream().toList();
        Map<Long, OkrTaskBriefDTO> briefs = okrTaskGateway.mapTaskBriefs(taskIds);

        int support = 0;
        int milestone = 0;
        int finished = 0;
        int overdue = 0;
        int reachedMilestone = 0;
        int overdueMilestone = 0;
        for (Map.Entry<Long, String> e : milestoneByTask.entrySet()) {
            OkrTaskBriefDTO brief = briefs.get(e.getKey());
            if (brief == null) {
                // 任务已删除：关联行还在但任务没了。不计入任何统计，
                // 否则「3 个支撑任务」里会有 1 个永远不可能完成
                continue;
            }
            boolean isMilestone = "1".equals(e.getValue());
            if (isMilestone) {
                milestone++;
            } else {
                support++;
            }
            if (Boolean.TRUE.equals(brief.getFinished())) {
                finished++;
                if (isMilestone) {
                    // 里程碑只认 finished，不认 progress=100。见类注释：里程碑必须被「跨过」
                    reachedMilestone++;
                }
            }
            if (Boolean.TRUE.equals(brief.getOverdue())) {
                overdue++;
                if (isMilestone) {
                    overdueMilestone++;
                }
            }
        }

        // 「可以催更新指标了」的判据：
        // - 有里程碑时，里程碑全部跨过（里程碑是路径节点，跨完说明路走完了）
        // - 无里程碑时，全部任务完成
        // 两种情况都要求至少有一个关联任务，避免空 KR 常驻提示
        int total = support + milestone;
        boolean suggestUpdate;
        if (milestone > 0) {
            suggestUpdate = reachedMilestone == milestone;
        } else {
            suggestUpdate = total > 0 && finished == total;
        }

        return new LinkProfile(support, milestone, finished, reachedMilestone,
                overdue, overdueMilestone, suggestUpdate, overdue > 0);
    }

    /**
     * 关联画像（只读）。
     *
     * <p>20261010-chenweihua：<b>刻意不提供任何 ratio / rate / 占比字段</b>。
     * 「3 个支撑任务中 1 个已完成」是事实；「完成率 33%」是一个看起来可以直接
     * 塞进 KR 进度条的数字。本类存在的全部意义就是不让后者的诞生——
     * 一旦有了这个字段，迟早会有页面拿它当 KR 进度，红线就此失守。
     * 需要展示比例时由前端用计数自行呈现，且必须在 UI 上明确标注是「任务完成情况」。
     *
     * @param supportCount          支撑型任务数（link_type=support 且任务存活）
     * @param milestoneCount        里程碑型任务数
     * @param finishedCount         已完成任务数（两类合计）
     * @param reachedMilestoneCount 已跨过的里程碑数
     * @param overdueCount          逾期任务数（两类合计）
     * @param overdueMilestoneCount 逾期里程碑数（单独暴露：路径上的断点最该被看见）
     * @param suggestUpdate         是否建议更新指标值
     * @param risk                  是否进入风险信号
     */
    public record LinkProfile(int supportCount, int milestoneCount, int finishedCount,
                              int reachedMilestoneCount, int overdueCount,
                              int overdueMilestoneCount, boolean suggestUpdate, boolean risk) {

        /** 空画像：无关联任务 */
        static LinkProfile empty() {
            return new LinkProfile(0, 0, 0, 0, 0, 0, false, false);
        }

        /** 是否登记了里程碑。没有里程碑的 KR 走「全部任务完成」这条判据 */
        public boolean hasMilestone() {
            return milestoneCount > 0;
        }

        /** 里程碑是否全部跨过。无里程碑时返回 false（因为「没有里程碑」不等于「跨完了」） */
        public boolean milestonesAllReached() {
            return milestoneCount > 0 && reachedMilestoneCount == milestoneCount;
        }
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
        // M10 接线：这条路径从「任务」反向查 OKR，是跨部门探测的入口——
        // 拿任意 taskId 就能问出它属于哪个 KR/部门，因此逐条按 KR 可见性过滤
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        return taskLinkRepository.selectByTaskId(taskId).stream()
                .filter(l -> l.getKeyResultId() != null && isKeyResultReadable(scope, l.getKeyResultId()))
                .toList();
    }

    /** 查某周期的全部关联（报表用） */
    public List<FeOkrTaskLink> listByCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        // M10 接线：报表会汇总整周期的关联关系，必须只保留可见 KR 的部分
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        return taskLinkRepository.selectByCycleId(cycleId).stream()
                .filter(l -> l.getKeyResultId() != null && isKeyResultReadable(scope, l.getKeyResultId()))
                .toList();
    }
}
