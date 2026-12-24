package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrPlan;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.application.support.OkrKeyResultVisibility;
import org.flowengine.okr.domain.enums.CheckinGranularityEnum;
import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.service.ProgressCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 打卡应用服务（方案 §4 M4，6 项：周打卡、补卡、信心度、阻塞登记、漏填提醒、打卡历史）。
 *
 * <p>：<b>本类是 KR 进度的唯一合法写入口</b>。
 * 全系统只有 {@link #submit} 与 {@link #updateCurrentValue} 能改
 * {@code fe_okr_key_result.current_value}，再由它推算 progress 与建议分。
 * 任务完成、项目进度都只是只读展示，永远流不到这里。
 *
 * <p>为什么把「回写 KR」和「写打卡」放在同一事务：打卡记录与 KR 当前值一旦不一致，
 * 看板上就会出现「历史打卡说 60，KR 说 30」的分裂，且没有自愈路径。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckinApplicationService {

    private final FeOkrCheckinRepository checkinRepository;
    private final FeOkrCycleRepository cycleRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final org.flowengine.okr.domain.repository.FeOkrObjectiveRepository objectiveRepository;
    private final org.flowengine.okr.application.support.OkrDataScopeResolver dataScopeResolver;
    /**
     * 计划仓储 + 任务关联仓储，仅 submit 的「打卡关联计划任务」校验用。
     * 开发时间：2026-11-10 作者：chenweihua —— 刻意追加在字段末尾，
     * 让三处既有手写构造点只需各补两个实参。
     */
    private final org.flowengine.okr.domain.repository.FeOkrPlanRepository planRepository;
    private final org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository taskLinkRepository;
    /**
     * 六档可见性的唯一实现所在。 C5）：打卡侧原先只有
     * 「公开墙 + 部门 + 负责人」三判据，目标选了 company / specified 的 KR 在打卡列表、
     * 日历里看不到，而计划树看得到 —— 同一份数据两套口径迟早漂移，故这里复用同一谓词。
     * 追加在字段末尾，让四处手写构造点各补一个实参。
     */
    private final ObjectiveApplicationService objectiveApplicationService;

    /**
     * 提交打卡（周卡 / 日卡，由 {@code checkin.granularity} 决定，缺省按周卡）。
     *
     * <p>：校验顺序刻意从「便宜且确定性高」到「贵」——
     * 先判空、再判周次、再查库。这样绝大多数错误输入不触发任何 DB 往返。
     *
     * <p>：周卡与日卡只共享「KR 存在、周期未归档」这两条前置，
     * 去重与回写各走各的判据。日卡刻意不占用周次格子（cycle_week 落 0），因为
     * 日历铺格、漏填提醒、最新信心度三处存量逻辑都按 cycle_week 取数——日卡一旦
     * 带上真实周次，就会出现「打了 5 张日卡却被判定为本周已汇报、日历第 3 周
     * 显示成某张日卡的值」，而这两类口径在产品上是明确不重复的。
     *
     * <p>：新增「打卡关联计划任务」校验（{@link #assertPlanTaskMatched}）——
     * KR 一旦上了计划层，打卡就必须说明推进的是哪条计划/任务；没有计划的历史 KR 不受影响。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submit(FeOkrCheckin checkin) {
        if (checkin == null) {
            throw new ServiceException("打卡信息不能为空");
        }
        if (checkin.getKeyResultId() == null) {
            throw new ServiceException("打卡必须指定关键结果");
        }
        CheckinGranularityEnum granularity = FeOkrCheckin.resolveGranularity(checkin.getGranularity());
        boolean dayCard = granularity == CheckinGranularityEnum.DAY;
        if (dayCard) {
            // 日卡的去重判据是「哪天」，所以日期必须在查重之前定下来；缺省取今天
            if (checkin.getCheckinDate() == null) {
                checkin.setCheckinDate(LocalDate.now());
            }
        } else {
            checkin.requireWeek();
        }

        // C3）：写侧也要过可见性。打卡是 KR 进度的唯一写入口，
        // 原先任何持 okr:checkin:edit 的人都能凭 krId 给别的部门的关键结果提交读数并覆盖当前值。
        FeOkrKeyResult kr = requireKeyResultReadable(checkin.getKeyResultId());
        // 五级结构下「打卡要关联计划任务」，见方法注释
        assertPlanTaskMatched(checkin, kr);

        FeOkrCycle cycle = requireCycle(kr.getCycleId(), checkin.getCycleWeek());
        // 归档周期是只读快照：允许补卡会让已封存的评分与排名发生变动
        if (cycle.isArchived()) {
            throw new ServiceException("周期已归档，不能再打卡");
        }
        // C4）：week_count 可空（迁移前的存量行、只填了起止日期的周期），
        // 判空必须前置 —— 原先先解包比较再判 >0，空值周期一打卡就 NPE 变 500。
        // 与 calendar() 里「null 当 0 处理」的口径统一：没设总周数就不做上界校验。
        if (!dayCard && cycle.getWeekCount() != null && cycle.getWeekCount() > 0
                && checkin.getCycleWeek() > cycle.getWeekCount()) {
            throw new ServiceException("打卡周次超出周期范围（共 " + cycle.getWeekCount() + " 周）");
        }

        // 回写开关：默认写。日卡只在「这张日卡是最新读数」时才写，见下方判据
        boolean backfill = true;
        if (dayCard) {
            // 日卡查重与读数判据共用同一次取数：都是「这条 KR 的全部打卡」，
            // 拆成两个查询只是多一次往返，而单条 KR 的历史行数受周期周数天然封顶
            List<FeOkrCheckin> krHistory = checkinRepository.selectByKeyResultId(checkin.getKeyResultId());
            LocalDate theDay = checkin.getCheckinDate();
            boolean duplicated = krHistory.stream()
                    .anyMatch(c -> CheckinGranularityEnum.ofCode(c.getGranularity()) == CheckinGranularityEnum.DAY
                            && theDay.equals(c.getCheckinDate()));
            if (duplicated) {
                throw new ServiceException("该关键结果当天已打卡，请修改原记录而不是重复打卡");
            }
            backfill = FeOkrCheckin.isFreshestReading(krHistory, theDay);
        } else {
            // 同一 KR 同一周只有一条：否则「本周达成度」会有多种读数
            FeOkrCheckin exist = checkinRepository.selectByKrAndWeek(checkin.getKeyResultId(), checkin.getCycleWeek());
            if (exist != null) {
                throw new ServiceException("该关键结果本周已打卡，请修改原记录而不是重复打卡");
            }
        }

        kr.requireMetricValue(checkin.getCurrentValue());
        FeOkrCheckin.validateConfidence(checkin.getConfidence());

        // 继承关系由 KR 决定、缺省只补空，规则在实体上（日卡周次落 0 也在那里）
        checkin.initForSubmit(kr, granularity);

        Long id = checkinRepository.insert(checkin);
        if (backfill) {
            backfillKeyResult(kr, checkin.getCurrentValue());
        }
        return id;
    }

    /**
     * AI 能力入口（OKR 域 G3）：为本人负责的 KR 记录进展并同步当前值与进度（等价 okr.checkin.create 直写语义）。
     *
     * <p>权限口径与原直写一致：所属目标的负责人/创建人（{@link FeOkrObjective#isAuthor(Long)}），
     * 不依赖登录态（避免无登录上下文时数据范围解析 fail-closed 误拒）。
     * <p>粒度取日卡（{@code granularity=day}，cycle_week 落 0），对应原直写省略 cycle_week（库默认 0）的语义；
     * 打卡日取今天。日卡同一天重复打卡会被领域拒绝（原直写允许同日多条）。
     * <p>plans/tasks 门禁：领域「KR 有打卡要关联计划任务」规则在 {@link #assertPlanTaskMatched} 保持生效；
     * 能力参数扩展 planId/taskId 后带计划 KR 才可打卡（ADR-002 决策 2：扩参数不动领域门禁）。
     * <p>与原直写的差异（已登记 ADR-002 领域侧差异）：
     * confidence 接收领域枚举码（on_track/at_risk/off_track），原能力为 0-1 数值，数值→枚举映射由网关处理；
     * 本入口在打卡后**同步回写** KR.confidence 与 fe_okr_objective.progress 快照列——
     * 读侧（看板健康率/三档卡片/风险干预扫描、目标列表与对齐树、全局搜索）直接读这两列，
     * 不回写就会出现「打卡成功但界面停在旧值」。目标进度用领域加权口径，而非原直写的 AVG。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFromCapability(String tenantId, Long userId, Long krId,
                                                    BigDecimal currentValue, String confidence,
                                                    String progressDesc, Long planId, Long taskId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "CheckinApplicationService.create");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        Long validatedKrId = krId;
        if (validatedKrId == null) {
            throw new ServiceException("krId 不能为空");
        }
        if (currentValue == null) {
            throw new ServiceException("currentValue 不能为空");
        }
        String normalizedConfidence = confidence == null || confidence.isBlank()
                ? ConfidenceEnum.ON_TRACK.getCode() : confidence.trim();
        FeOkrCheckin.validateConfidence(normalizedConfidence);
        String normalizedDesc = progressDesc == null || progressDesc.isBlank() ? null : progressDesc.trim();
        if (normalizedDesc != null && normalizedDesc.length() > 2000) {
            throw new ServiceException("progressDesc 长度不能超过 2000");
        }

        FeOkrKeyResult kr = keyResultRepository.selectById(validatedKrId);
        FeOkrObjective objective = kr == null || kr.getObjectiveId() == null
                ? null : objectiveRepository.selectById(kr.getObjectiveId());
        if (kr == null || objective == null || !objective.isAuthor(userId)) {
            throw new ServiceException("KR 不存在或仅目标负责人可打卡: id=" + validatedKrId);
        }
        FeOkrCycle cycle = requireCycle(kr.getCycleId(), null);
        if (cycle.isArchived()) {
            throw new ServiceException("周期已归档，不能再打卡");
        }

        FeOkrCheckin checkin = new FeOkrCheckin();
        checkin.setKeyResultId(validatedKrId);
        checkin.setCurrentValue(currentValue);
        checkin.setConfidence(normalizedConfidence);
        checkin.setProgressDesc(normalizedDesc);
        checkin.setPlanId(planId);
        checkin.setTaskId(taskId);
        checkin.setGranularity(CheckinGranularityEnum.DAY.getCode());
        checkin.setCheckinDate(LocalDate.now());
        checkin.setOwnerId(kr.getOwnerId() == null ? userId : kr.getOwnerId());
        // 领域门禁：KR 一旦上了计划层，打卡必须带归属正确的 planId/taskId
        assertPlanTaskMatched(checkin, kr);

        List<FeOkrCheckin> krHistory = checkinRepository.selectByKeyResultId(validatedKrId);
        LocalDate theDay = checkin.getCheckinDate();
        boolean duplicated = krHistory.stream()
                .anyMatch(c -> CheckinGranularityEnum.ofCode(c.getGranularity()) == CheckinGranularityEnum.DAY
                        && theDay.equals(c.getCheckinDate()));
        if (duplicated) {
            throw new ServiceException("该关键结果当天已打卡，请修改原记录而不是重复打卡");
        }
        boolean backfill = FeOkrCheckin.isFreshestReading(krHistory, theDay);

        kr.requireMetricValue(currentValue);
        checkin.initForSubmit(kr, CheckinGranularityEnum.DAY);
        Long id = checkinRepository.insert(checkin);
        if (backfill) {
            backfillKeyResult(kr, currentValue);
        }
        // 读侧仍直接读这两列的落库快照（看板健康率与三档卡片、风险干预扫描读 KR.confidence；
        // 目标列表/树/详情、统计对齐树、全局搜索读 fe_okr_objective.progress），
        // AI 打卡路径若不同步回写，就会出现「打卡成功但看板与目标进度停在旧值」。
        // 目标进度用领域统一的加权口径（与对齐树的 avgProgress、/progress 接口一致），
        // 而不是原直写的 AVG(progress)——两套算法并存正是读侧长期背离的来源。
        kr.setConfidence(normalizedConfidence);
        keyResultRepository.update(kr);
        objective.setProgress(ProgressCalculator.weightedPercent(
                keyResultRepository.selectByObjectiveId(objective.getId())));
        objectiveRepository.update(objective);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("checkinId", String.valueOf(id));
        out.put("progress", backfill ? kr.getProgress() : null);
        out.put("currentValue", currentValue);
        out.put("created", true);
        return out;
    }

    /**
     * 打卡关联计划/任务的归属校验（。
     *
     * <p>产品规则：「kr 有打卡要关联计划任务」。落地为三条判据：
     * <ol>
     *   <li><b>该 KR 下已有计划 → 打卡必须选计划</b>（用 countByKrId 判定）。
     *       没有计划的历史 KR 完全不受影响，老打卡入口的行为一字不变。</li>
     *   <li><b>给了计划 → 计划必须属于这个 KR</b>。选错 KR 的计划会让周报按计划聚合时
     *       把进展记到别人的分支下。</li>
     *   <li><b>给了任务 → 任务必须关联到这个 KR，且关联行就挂在所选计划下</b>
     *       （未选计划时只要求挂到 KR）。否则「这条打卡推进了哪个计划」在库里对不上。</li>
     * </ol>
     *
     * <p>刻意只在 {@code submit} 校验，不在 {@code updateCurrentValue} 上补——
     * 修正是改读数，不是重新汇报一次归属；给历史记录硬塞计划归属反而会让
     * 已归档的周报口径发生漂移。
     */
    private void assertPlanTaskMatched(FeOkrCheckin checkin, FeOkrKeyResult kr) {
        Long planId = checkin.getPlanId();
        Long taskId = checkin.getTaskId();
        if (planId == null && planRepository.countByKrId(kr.getId()) > 0) {
            throw new ServiceException("本次打卡请选择对应的计划");
        }
        if (planId != null) {
            FeOkrPlan plan = planRepository.findById(planId);
            if (plan == null) {
                throw new ServiceException("计划不存在或已删除");
            }
            if (!kr.getId().equals(plan.getKrId())) {
                throw new ServiceException("计划不属于该关键结果，请重新选择");
            }
        }
        if (taskId == null) {
            return;
        }
        FeOkrTaskLink link = taskLinkRepository.selectByKrAndTask(kr.getId(), taskId);
        if (link == null) {
            throw new ServiceException("打卡关联的任务未挂在该关键结果下，请重新选择");
        }
        if (planId != null && !planId.equals(link.getPlanId())) {
            throw new ServiceException("所选任务不属于该计划，请重新选择");
        }
    }

    /**
     * 修正已提交打卡的指标值（改错数、补录实测值）。
     *
     * <p>：只允许改 currentValue 与描述性字段，<b>不允许改周次</b>——
     * 改周次等于把一条记录搬进另一周的统计，会让两周的历史都变，且没有审计痕迹。
     * 真要换周次应当删掉重打（留下删除记录）。
     *
     * <p>：改值不再无条件回写 KR 当前值，被修正的记录必须自己就是最新读数，
     * 判据见 {@link #isFreshestCorrection}。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateCurrentValue(Long checkinId, BigDecimal currentValue) {
        FeOkrCheckin exist = requireEditableCheckin(checkinId);
        // 改值会牵动 KR 当前值与评分，按「该 KR 是否在我的可见范围内」准入（审计 C3）
        FeOkrKeyResult kr = requireKeyResultReadable(exist.getKeyResultId());
        kr.requireMetricValue(currentValue);

        // 修正读数走的是这条口，原先绕过了 submit 里的「最新读数」判据 ——
        // 管理员改一笔上个月的历史读数，就会把 KR 当前值冲回旧数；而当前值一旦错位，进度、
        // 状态、达成风险全跟着错，且事后没有任何入口能看出错在哪一步。
        boolean freshestReading = isFreshestCorrection(exist);
        exist.setCurrentValue(currentValue);
        checkinRepository.update(exist);
        // 只有被修正的这条自己是最新读数才回写。这里比 submit 更严（周卡在 submit 里总是回写）：
        // 提交周卡时它就是本周的当前汇报，而修正可能发生在几周之后，改的是早已过去的数据。
        if (freshestReading) {
            backfillKeyResult(kr, currentValue);
        }
    }

    /**
     * 修正历史读数时该不该回写 KR 当前值：只有被修正的这条本身就是最新读数才回写。
     *
     * <p>：打卡日期为空的是日粒度上线前的存量行（无从判断新旧），
     * 按上线前的语义照常回写，同时省掉一次历史查询。非空时取该 KR 的读数历史比一次最大
     * 打卡日期 —— 这是本方法唯一多出来的查询，命中 idx_okr_checkin_kr，行数受周期周数封顶。
     */
    private boolean isFreshestCorrection(FeOkrCheckin exist) {
        if (exist.getCheckinDate() == null) {
            return true;
        }
        List<FeOkrCheckin> krHistory = checkinRepository.selectByKeyResultId(exist.getKeyResultId());
        return FeOkrCheckin.isFreshestReading(krHistory, exist.getCheckinDate());
    }

    /**
     * 更新打卡的文字与信心度（不改指标值）。
     * 与 updateCurrentValue 分开是因为二者风险不同——
     * 改数值会牵动评分，改描述不会。合成一个方法会让「只改描述」也走上重算评分的路径。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateNarrative(Long checkinId, String confidence, String progressDesc) {
        FeOkrCheckin exist = requireEditableCheckin(checkinId);
        // 信心度与进展描述同样是对外汇报的过程数据，准入判据与改值一致（审计 C3）
        requireKeyResultReadable(exist.getKeyResultId());
        if (StringUtils.hasText(confidence)) {
            FeOkrCheckin.validateConfidence(confidence);
            exist.setConfidence(confidence);
        }
        exist.setProgressDesc(progressDesc);
        checkinRepository.update(exist);
    }

    /**
     * 查某 KR 的打卡历史，按周次升序（打卡日历按周排列）。
     *
     * <p> 接线）：打卡历史逐周带<b>指标读数、信心度、
     * 进度描述</b>，是比 KR 列表更细的绩效过程数据——一个部门的能力短板
     * 从「连续几周低信心度 + 描述里的困难」里一眼可见。因此跨部门必须拦住。
     */
    public List<FeOkrCheckin> history(Long keyResultId) {
        return history(keyResultId, null);
    }

    /**
     * 查某 KR 的打卡历史，可按粒度过滤。
     *
     * <p>：{@code granularity} 为空返回全部——老页面只看得到
     * 周卡的那个结果不能因为新增筛选参数而改变；前端日打卡 tab 传 day 只拉日卡。
     * 过滤放在内存里而不进仓储：本方法本来就一次取该 KR 的全部打卡（行数受周期周数
     * 与天数天然封顶），为此加一个带粒度参数的端口方法要让所有实现和测试桩跟着改签名，
     * 换来的只是少传几行数据。
     *
     * @param keyResultId KR 主键
     * @param granularity week 只看周卡 / day 只看日卡 / 空 全部
     */
    public List<FeOkrCheckin> history(Long keyResultId, String granularity) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        CheckinGranularityEnum filter = null;
        if (StringUtils.hasText(granularity)) {
            if (!CheckinGranularityEnum.contains(granularity)) {
                throw new ServiceException("非法打卡粒度：" + granularity + "（仅支持 week 周打卡 / day 日打卡）");
            }
            filter = CheckinGranularityEnum.ofCode(granularity);
        }
        requireKeyResultReadable(keyResultId);
        final CheckinGranularityEnum wanted = filter;
        return checkinRepository.selectByKeyResultId(keyResultId).stream()
                .filter(c -> wanted == null || wanted == CheckinGranularityEnum.ofCode(c.getGranularity()))
                .sorted(Comparator.comparing(FeOkrCheckin::getCycleWeek,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /**
     * 最新信心度。
     * 返回 Optional 而非 null 或抛异常——
     * 「还没打过卡」是完全正常的状态（周期刚开始），调用方不应为此写 try/catch。
     *
     * <p>M10 接线：<b>本方法刻意「失败即空」而不是抛异常</b>，与 history 的处理相反。
     * 原因是本方法的契约就是「拿不到就返回空」——它已经被调用方（风险信号计算）
     * 当作「无信心度」消费。若这里改成抛异常，越权者与「这个 KR 没打过卡」
     * 的表现会完全不同，反而成为一个探测接口：抛异常 = 该 KR 存在但无权，
     * 返回空 = 存在且无打卡。两者都返回空，就无法据此判断 KR 是否存在。
     *
     * <p>代价是「无权」被静默成「无数据」。这是可接受的：需要区分时，
     * 调用方走 {@link #history}（那里明确抛异常）。
     */
    public Optional<String> latestConfidence(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
        // 与 history / calendar 同一判据（六档可见性），只是这里无权时归一为「空」而不是抛异常
        if (kr == null || !keyResultReadable(kr, scope)) {
            // 不存在 / 无权 / deniesAll 一律归一为「空」——见方法注释
            return Optional.empty();
        }
        // 「最新一条」必须比到日粒度：日打卡模式下同一周会有 5~7 条记录，它们的 cycleWeek 相同，
        // 而 selectByKeyResultId 是按 (cycle_week, id) 升序返回的。
        // 只比 cycleWeek 时 Stream.max 对「相等」保留先出现的元素，于是取到的是本周<b>第一次</b>打卡
        // —— 风险信号读到的信心度永远是周一那条，周中恶化了也看不出来（ 审计 B9）。
        return checkinRepository.selectByKeyResultId(keyResultId).stream()
                .filter(c -> StringUtils.hasText(c.getConfidence()))
                .max(FeOkrCheckin.BY_SUBMIT_ASC)
                .map(FeOkrCheckin::getConfidence);
    }

    /**
     * 分页查打卡。
     *
     * <p> 接线）：先取可见 KR 集合，再按集合过滤。
     *
     * <p> B4）：可见集合改为<b>下推成 SQL 的 {@code IN}</b>，
     * 不再「取 10 万行 → 内存 filter → 手工 subList」。旧写法有两个代价：
     * 一是每次翻页都把整个周期的打卡行（接入日打卡后可达数万行）搬进 JVM 再丢掉，
     * 二是 total 只能取内存条数，一旦真超过扫描上限就会静默少一页。
     * 下推后 total 与页内行由数据库按同一条件算出，两者天然一致。
     *
     * <p>空集合仍在上层短路：不短路就是一次无意义的查询，而实现侧对空集合的
     * 处理（返回空页）与被跳过（{@code IN ()} 被 MP 忽略 = 放出全公司打卡）只有一线之隔，
     * 所以短路留在这里，语义在端口注释与实现里各写一遍。
     */
    public PageResult<FeOkrCheckin> page(int pageNum, int pageSize, Long cycleId,
                                         Long keyResultId, Long ownerId) {
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            return PageResult.empty(pageNum, pageSize);
        }
        if (keyResultId != null) {
            FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
            // 指定了某个 KR 却无权看（或不存在）⇒ 空结果，而不是忽略参数后在更大范围里翻找
            if (kr == null || !keyResultReadable(kr, scope)) {
                return PageResult.empty(pageNum, pageSize);
            }
            return checkinRepository.selectPage(pageNum, pageSize, cycleId, keyResultId, ownerId, null);
        }
        if (cycleId == null) {
            // C1）：原先这里「没有周期 = 不加可见限制」，
            // 等于任何拿到该入口的用户都能翻全公司打卡。可见性判定必须以「可枚举的 KR 集合」
            // 为单位，而跨周期枚举 KR 集合的代价与越权面都不划算，故直接拒绝：
            // 前端所有打卡取数都经 useOkrPage，取数前必已 ensureCycleLoaded，正常调用永远带周期，
            // 真到了「当前周期解析不出来」的时候，报一句可读的错也比静默给空列表/全量列表好。
            throw new ServiceException("打卡列表必须指定周期");
        }
        Set<Long> visibleKrIds = visibleKeyResultIds(scope, cycleId);
        if (visibleKrIds.isEmpty()) {
            return PageResult.empty(pageNum, pageSize);
        }
        return checkinRepository.selectPage(pageNum, pageSize, cycleId, null, ownerId, visibleKrIds);
    }

    /**
     * 取 KR 并断言它在当前可见范围内，不存在与无权合并为同一句拒绝。
     *
     * <p>：KR 部门为空时回退到所属目标，与
     * {@code KeyResultApplicationService.detail} 同一口径——两处不一致会出现
     * 「KR 详情打不开、但它的打卡历史能翻」这种绕过路径。
     *
     * <p> C2 / C3）：这是打卡侧<b>读写两侧共用</b>的唯一准入口——
     * 读侧（history / calendar）与写侧（submit / 改值 / 改文案 / 删卡）必须同一口径，
     * 否则「日历能打开、列表看不到」这类绕过路径会一直存在；写侧按 id 直改更是直接的 IDOR。
     * 返回实体而不是 void：改值、回写进度这些路径本来就要用这行 KR，分开查是白多一次往返。
     */
    private FeOkrKeyResult requireKeyResultReadable(Long keyResultId) {
        FeOkrKeyResult kr = keyResultId == null ? null : keyResultRepository.selectById(keyResultId);
        if (kr == null) {
            // 不存在与无权在这里合并为不可见：不区分反而更安全（不泄露「这个 id 存在」）
            throw new ServiceException("关键结果不存在或超出你的数据可见范围");
        }
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (!keyResultReadable(kr, scope)) {
            throw new ServiceException("无权访问该关键结果的打卡数据：超出你的数据可见范围");
        }
        return kr;
    }

    /**
     * 写侧（改值 / 改文案 / 删卡）的公共前置：打卡 id 必填且记录存在。
     *
     * <p> C3）：这三处原先各自 {@code selectById} 后直接改库，
     * 凭 id 就能动别人的历史读数。这里只负责「记录在不在」，「归不归你管」由调用方紧接着
     * 用 {@link #requireKeyResultReadable} 判 —— 分开写是因为改值路径本来就要用那行 KR 实体，
     * 合进一个方法反而会让不需要 KR 的删卡路径多背一个返回值。
     */
    private FeOkrCheckin requireEditableCheckin(Long checkinId) {
        if (checkinId == null) {
            throw new ServiceException("打卡 id 不能为空");
        }
        FeOkrCheckin exist = checkinRepository.selectById(checkinId);
        if (exist == null) {
            throw new ServiceException("打卡记录不存在或已删除");
        }
        return exist;
    }

    /**
     * 某周期内可见的 KR id 集合。
     *
     * <p>SQL 条数固定为 3：本周期 KR 一次、这些 KR 涉及的目标一次、我的协作人目标名单一次
     * （{@link ObjectiveApplicationService#readableObjectiveIds} 内部批量取，部门子树共享缓存），
     * 与周期内目标/KR 的数量无关。
     *
     * <p> C5→C10）：判定本体抽到 {@link OkrKeyResultVisibility}，
     * 打卡 / 计划 / 任务关联 / KR 四条读路径共用同一份口径；
     * 本类只保留「把父目标取到手」这部分，批量路径仍靠外面的 Map 复用，不退化成 N+1。
     */
    private Set<Long> visibleKeyResultIds(OkrDataScopeApplier scope, Long cycleId) {
        List<FeOkrKeyResult> krs = keyResultRepository.selectByCycleId(cycleId);
        if (krs.isEmpty()) {
            return Set.of();
        }
        Set<Long> objectiveIds = krs.stream()
                .map(FeOkrKeyResult::getObjectiveId)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        Map<Long, FeOkrObjective> objectiveById = objectiveIds.isEmpty()
                ? Map.of()
                : objectiveRepository.selectByIds(objectiveIds).stream()
                        .collect(java.util.stream.Collectors.toMap(FeOkrObjective::getId, o -> o));
        Set<Long> readableObjectiveIds = objectiveApplicationService
                .readableObjectiveIds(objectiveById.values(), scope);
        return OkrKeyResultVisibility
                .filterReadable(krs, objectiveById::get, o -> readableObjectiveIds.contains(o.getId()), scope)
                .stream()
                .map(FeOkrKeyResult::getId)
                .collect(java.util.stream.Collectors.toSet());
    }

    /**
     * 单条 KR 的可见性。判据在 {@link OkrKeyResultVisibility}（四个服务共用一份），
     * 本类只负责按 {@code objectiveId} 把父目标取出来。
     */
    private boolean keyResultReadable(FeOkrKeyResult keyResult, OkrDataScopeApplier scope) {
        FeOkrObjective parent = keyResult.getObjectiveId() == null
                ? null
                : objectiveRepository.selectById(keyResult.getObjectiveId());
        return OkrKeyResultVisibility.readable(keyResult, parent,
                o -> objectiveApplicationService.readable(o, scope), scope);
    }

    /**
     * 打卡日历（方案 §4 M4 第 3 项）。
     *
     * <p>：日历必须<b>铺满周期全部周次</b>，未打卡的周次也要占格。
     * 只返回有打卡的周次会让日历变成一份普通列表——日历的价值恰恰在于
     * 「一眼看出第 4、7、9 周是空的」，缺格会让使用者误以为那几周不存在。
     *
     * <p>未打卡格子的指标值刻意返回 {@code null} 而不是 0：0 是一个合法读数
     * （本期真的做到 0），用它表示「没填」会让两者无法区分。
     *
     * @param keyResultId KR 主键
     * @return 按周次升序的格子列表；整周期一格的默认入口见重载
     */
    public List<CalendarCell> calendar(Long keyResultId) {
        return calendar(keyResultId, null, null);
    }

    /**
     * 打卡日历（可收窄周次区间）。
     *
     * @param keyResultId KR 主键
     * @param weekFrom    起始周次（含）；为 null 时从第 1 周开始
     * @param weekTo      结束周次（含）；为 null 时到周期末（或最后一条打卡所在周）
     */
    public List<CalendarCell> calendar(Long keyResultId, Integer weekFrom, Integer weekTo) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        // C2）：旧口径在这里只判「KR 存不存在」，等于绕过整条可见性链路
        // ——任何人凭 KR id 就能翻到别人关键结果的逐周读数与信心度。
        // 日历铺格后面还要用 kr.getCycleId() 与 kr.getWeekCount() 之外的周期字段，故复用
        // requireKeyResultReadable 拿回的实体：它比原先多查一次 objective，但把「存在性」
        // 与「权限」两件事并成一条 SQL 路径上的同一个判据，不再有第二个入口漏判。
        FeOkrKeyResult kr = requireKeyResultReadable(keyResultId);

        List<FeOkrCheckin> history = checkinRepository.selectByKeyResultId(keyResultId);
        Map<Integer, FeOkrCheckin> byWeek = new HashMap<>();
        int maxCheckedWeek = 0;
        for (FeOkrCheckin c : history) {
            if (c.getCycleWeek() == null) {
                continue;
            }
            byWeek.put(c.getCycleWeek(), c);
            maxCheckedWeek = Math.max(maxCheckedWeek, c.getCycleWeek());
        }

        FeOkrCycle cycle = kr.getCycleId() == null ? null : cycleRepository.selectById(kr.getCycleId());
        int totalWeeks = cycle == null || cycle.getWeekCount() == null ? 0 : cycle.getWeekCount();
        if (totalWeeks <= 0) {
            // 周期未设总周数：退化为「按已有打卡的最大周次铺格」，避免返回一张空日历
            totalWeeks = maxCheckedWeek;
        }

        int from = weekFrom == null ? 1 : Math.max(1, weekFrom);
        int to = weekTo == null ? totalWeeks : weekTo;
        if (to < from) {
            return List.of();
        }

        List<CalendarCell> cells = new ArrayList<>();
        for (int week = from; week <= to; week++) {
            FeOkrCheckin hit = byWeek.get(week);
            cells.add(new CalendarCell(week, hit != null,
                    hit == null ? null : hit.getCurrentValue(),
                    hit == null ? null : hit.getConfidence(),
                    hit == null ? null : hit.getCheckinDate()));
        }
        return cells;
    }

    /** 逻辑删除打卡。：删卡不回滚 KR 的 currentValue 是刻意的—— */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrCheckin exist = requireEditableCheckin(id);
        requireKeyResultReadable(exist.getKeyResultId());
        checkinRepository.deleteById(exist.getId());
    }

    // ---------- 内部 ----------

    /**
     * 回写 KR 的当前值、进度与建议分。
     *
     * <p>：三个字段必须一起写，规则收在 {@link FeOkrKeyResult#applyReading}——
     * 与 KeyResultApplicationService.calcAndFillProgress 共用同一个写入口，
     * 两处各写一遍迟早出现「一处改了公式另一处没改」的分裂。
     */
    private void backfillKeyResult(FeOkrKeyResult kr, BigDecimal currentValue) {
        if (currentValue == null) {
            // 里程碑型 KR 没有数值，打卡只留文字记录，不回写数值字段
            return;
        }
        kr.applyReading(currentValue);
        keyResultRepository.update(kr);
    }

    private FeOkrCycle requireCycle(Long cycleId, Integer cycleWeek) {
        if (cycleId == null) {
            throw new ServiceException("关键结果未关联周期，无法打卡");
        }
        FeOkrCycle cycle = cycleRepository.selectById(cycleId);
        if (cycle == null) {
            throw new ServiceException("周期不存在或已删除（周次 " + cycleWeek + "）");
        }
        return cycle;
    }

    /**
     * 打卡日历的一格（一周）。
     * record 而非实体——这是一次查询的投影，不落库。
     *
     * @param cycleWeek    第几周
     * @param checked      该周是否已打卡
     * @param currentValue 当周指标值；未打卡为 {@code null}（不填 0，避免与「达成 0」混淆）
     * @param confidence   当周信心度；未打卡为 {@code null}
     * @param checkinDate  打卡日期；未打卡为 {@code null}
     */
    public record CalendarCell(Integer cycleWeek, boolean checked, BigDecimal currentValue,
                               String confidence, LocalDate checkinDate) {
    }
}
