package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrReport;
import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.RelationSourceTypeEnum;
import org.flowengine.okr.domain.enums.ReportStatusEnum;
import org.flowengine.okr.domain.enums.ReportTypeEnum;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

/**
 * 20261110-chenweihua
 * OKR 报告应用服务（日报 / 周报 / 月报 / 复盘）。
 *
 * <p>报告是<b>叙述性</b>内容，与打卡是两条独立记录链：打卡写指标数值并回写 KR 当前值，
 * 报告只存 KPTP 五段正文，不回写任何数值、不参与进度与风险计算。同一个 KR 同一周既可以
 * 有打卡也可以有周报，互不重复。
 *
 * <p>报告与业务对象的挂接（关联项目、关联 KR、关联目标、关联日程、关联流程实例、关联合同、
 * 关联客户）<b>不在本服务里做</b>：那一层已经由通用关联表 fe_okr_relation 承载，前端拿报告 id
 * 之外的 source 语义直接走 /okr/relation 即可。本服务只负责报告本身的正文与周期。
 *
 * <p>校验口径与 RelationApplicationService 一致：写路径先断言源对象<b>存在</b>，再断言
 * 源对象<b>可读</b>。报告比关联更敏感 —— 关联只是个 id 对，报告是写进别人目标下的正文，
 * 少了可见性断言就等于任何知道 objectiveId 的人都能往别人的私有目标上写日报、改日报、删日报。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportApplicationService {

    private final FeOkrReportRepository reportRepository;
    private final FeOkrObjectiveRepository objectiveRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final OkrDataScopeResolver dataScopeResolver;

    // ==================== 查询 ====================

    /** 某归属对象（目标 / KR）下的全部报告，按周期倒序。 */
    public List<FeOkrReport> listBySource(String sourceType, Long sourceId) {
        String type = requireSourceType(sourceType);
        if (sourceId == null) {
            throw new ServiceException("报告归属对象 id 不能为空");
        }
        assertSourceReadable(type, sourceId);
        return reportRepository.selectBySource(type, sourceId);
    }

    /** 报告详情。 */
    public FeOkrReport detail(Long id) {
        FeOkrReport report = requireReport(id);
        assertSourceReadable(report.getSourceType(), report.getSourceId());
        return report;
    }

    // ==================== 写入 ====================

    /**
     * 新增一份报告，返回主键 id。
     * <p>状态可以不传（默认草稿），也允许一步到位直接提交 —— 写日报的人多数不关心草稿态，
     * 强制「先存草稿再提交」两次往返只是白白麻烦用户。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long add(FeOkrReport report) {
        if (report == null) {
            throw new ServiceException("报告内容不能为空");
        }
        String sourceType = requireSourceType(report.getSourceType());
        Long sourceId = report.getSourceId();
        if (sourceId == null) {
            throw new ServiceException("报告归属对象 id 不能为空");
        }
        String reportType = requireReportType(report.getReportType());
        // 归属（目标 id / 周期 id）从源对象继承，不接受调用方传入：否则一份报告可以自称属于
        // 另一条目标，目标维度的汇总列表就会把不属于它的报告算进去（与打卡继承 KR 归属同口径）
        SourceOwnership ownership = requireReadableSource(sourceType, sourceId);

        LocalDate periodStart = resolvePeriod(reportType, report.getPeriodStart());
        assertPeriodFree(sourceType, sourceId, reportType, periodStart, ownership.cycleId());

        FeOkrReport entity = new FeOkrReport()
                .setSourceType(sourceType)
                .setSourceId(sourceId)
                .setObjectiveId(ownership.objectiveId())
                .setCycleId(ownership.cycleId())
                .setReportType(reportType)
                .setPeriodStart(periodStart)
                .setKeepText(report.getKeepText())
                .setProblemText(report.getProblemText())
                .setTryText(report.getTryText())
                .setUnfinishedText(report.getUnfinishedText())
                .setPlanText(report.getPlanText())
                .setConfidence(normalizeConfidence(report.getConfidence()))
                .setStatus(normalizeStatus(report.getStatus()))
                // del_flag 手工置 '0'：本模块 PO 没有 @TableField(fill=...)，公共填充只对 BaseEntity 生效
                .setDelFlag("0")
                .setCreateBy(LoginHelper.getUserId())
                .setCreateTime(LocalDateTime.now());
        Long id = reportRepository.insert(entity);
        log.info("OKR 报告新增 id={} [{}#{} {} 周期 {}] by user {}", id,
                sourceType, sourceId, reportType, periodStart, entity.getCreateBy());
        return id;
    }

    /**
     * 修改报告正文与周期。
     * <p>可改：五段正文、信心度、周期锚点（日期写错是常态，删掉重建会丢掉作者与创建时间）。
     * 周期不传即视为不改周期：前端只改正文时不必回传日期，否则复盘的成文日期会被
     * resolvePeriod 的空值兜底悄悄挪到今天。
     * <p>不可改：归属对象与报告类型 —— 改归属等于把别人目标下的报告搬到自己名下，
     * 改类型等于把一份日报凭空变成另一档，两者都会与既有行的唯一约束打架且事后无从解释。
     * 真要用别的类型，删掉重建（留下删除记录）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, FeOkrReport report) {
        FeOkrReport exist = requireReport(id);
        assertSourceReadable(exist.getSourceType(), exist.getSourceId());
        if (report == null) {
            throw new ServiceException("报告内容不能为空");
        }

        LocalDate periodStart = report.getPeriodStart() == null
                ? exist.getPeriodStart()
                : resolvePeriod(exist.getReportType(), report.getPeriodStart());
        if (!periodStart.equals(exist.getPeriodStart())) {
            // 换周期要重新判重：唯一性是按周期算的，原周期没占用不代表新周期空着
            assertPeriodFree(exist.getSourceType(), exist.getSourceId(), exist.getReportType(),
                    periodStart, exist.getCycleId());
        }
        // 先做入参校验再赋值：校验失败时异常要在实体被改动之前抛出，
        // 免得调用方捕获异常后拿到的还是一个被改了一半的对象（仓储层拿的就是这个引用）
        String confidence = normalizeConfidence(report.getConfidence());

        exist.setPeriodStart(periodStart)
                // 正文五段整体覆盖：传 null 就是把这段清空，仓储层的 update 显式列了字段、不会跳过 null
                .setKeepText(report.getKeepText())
                .setProblemText(report.getProblemText())
                .setTryText(report.getTryText())
                .setUnfinishedText(report.getUnfinishedText())
                .setPlanText(report.getPlanText())
                .setConfidence(confidence)
                .setUpdateBy(LoginHelper.getUserId());
        // 已提交的报告改内容后状态不回退成草稿：提交记录的是「作者确认过」，
        // 悄悄退成草稿会让上级以为这份还没写完
        reportRepository.update(exist);
    }

    /**
     * 草稿提交。已提交的报告重复提交视为非法 —— 静默幂等会让前端漏掉「这份早就交过了」这个信息。
     */
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        FeOkrReport exist = requireReport(id);
        assertSourceReadable(exist.getSourceType(), exist.getSourceId());
        if (ReportStatusEnum.SUBMITTED.getCode().equals(exist.getStatus())) {
            throw new ServiceException("该报告已提交，无需重复提交");
        }
        exist.setStatus(ReportStatusEnum.SUBMITTED.getCode())
                .setUpdateBy(LoginHelper.getUserId());
        log.info("OKR 报告提交 id={} by user {}", id, exist.getUpdateBy());
        reportRepository.update(exist);
    }

    /** 按 id 软删一份报告。 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrReport exist = requireReport(id);
        // 查存在 → 校验源可读 → 删除。少了中间一步，拿到一个报告 id 就能删别人目标下的日报
        assertSourceReadable(exist.getSourceType(), exist.getSourceId());
        reportRepository.deleteById(id);
        log.info("OKR 报告删除 id={} [{}#{} {} 周期 {}] by user {}", id,
                exist.getSourceType(), exist.getSourceId(), exist.getReportType(),
                exist.getPeriodStart(), LoginHelper.getUserId());
    }

    // ==================== 入参校验 ====================

    /** 源类型白名单 + 归一化：库里存小写 code， casing 不统一会让唯一索引把同一条看成两条。 */
    private String requireSourceType(String raw) {
        if (!RelationSourceTypeEnum.contains(raw)) {
            throw new ServiceException("报告归属类型不支持：" + raw + "，仅支持 objective(目标) / key_result(关键结果)");
        }
        return RelationSourceTypeEnum.ofCode(raw).getCode();
    }

    private String requireReportType(String raw) {
        if (!ReportTypeEnum.contains(raw)) {
            throw new ServiceException("报告类型不支持：" + raw + "，仅支持 day(日报) / week(周报) / month(月报) / review(复盘)");
        }
        return ReportTypeEnum.ofCode(raw).getCode();
    }

    /** 状态：不传按草稿落，传了必须是受支持的 code。 */
    private String normalizeStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return ReportStatusEnum.DRAFT.getCode();
        }
        if (!ReportStatusEnum.contains(raw)) {
            throw new ServiceException("报告状态不支持：" + raw + "，仅支持 draft(草稿) / submitted(已提交)");
        }
        return ReportStatusEnum.ofCode(raw).getCode();
    }

    /** 信心度：可空（报告里它只是作者的主观附注，不像打卡那样是必答项）；非空时归一化成小写 code。 */
    private String normalizeConfidence(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        for (ConfidenceEnum item : ConfidenceEnum.values()) {
            if (item.getCode().equalsIgnoreCase(raw)) {
                return item.getCode();
            }
        }
        throw new ServiceException("非法信心度：" + raw);
    }

    /**
     * 周期锚点归一化：把用户随手填的任何一天折算成该粒度的起点，写进 period_start。
     * <p>不归一化就不可能靠数据库拦住重复：用户今天写「11 月周报」填 11-10、明天又填 11-13，
     * 两个日期两条行，唯一索引形同虚设。折算后同周同月天然撞键。
     * <p>复盘例外：它的周期由 cycle_id 判定，period_start 只记成文日期，不传就是今天。
     */
    private LocalDate resolvePeriod(String reportType, LocalDate raw) {
        ReportTypeEnum type = ReportTypeEnum.ofCode(reportType);
        if (type == ReportTypeEnum.REVIEW) {
            LocalDate written = raw == null ? LocalDate.now() : raw;
            assertNotFuture(written, type);
            return written;
        }
        if (raw == null) {
            throw new ServiceException("报告周期不能为空");
        }
        LocalDate anchored = switch (type) {
            // 周报对齐周一，与 fe_okr_checkin.week_start 同口径，两边能按日期直接对上
            case WEEK -> raw.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> raw.withDayOfMonth(1);
            // 日报本来就是这一天；四档之外的类型不存在，兜底按日处理
            default -> raw;
        };
        assertNotFuture(anchored, type);
        return anchored;
    }

    /**
     * 不许预写未来的报告：日报写到明年，列表会凭空多出一堆没发生的周期，
     * 而且「今天」这份还得等明年才能补——唯一约束是按周期占坑的，坑被未来占掉就更写不了。
     */
    private void assertNotFuture(LocalDate periodStart, ReportTypeEnum type) {
        if (periodStart.isAfter(LocalDate.now())) {
            throw new ServiceException("不能预写未来的" + type.getLabel() + "：" + periodStart);
        }
    }

    /**
     * 同一归属对象 + 同一类型 + 同一周期只允许一份。
     * <p>这里是应用层预检，DB 的 uk_okr_report_source_period / uk_okr_report_review_cycle 才是
     * 并发的最终防线：两个人同时提交同一份周报，预检可能双双放过，唯一索引只会让后一个失败。
     */
    private void assertPeriodFree(String sourceType, Long sourceId, String reportType,
                                  LocalDate periodStart, Long cycleId) {
        ReportTypeEnum type = ReportTypeEnum.ofCode(reportType);
        if (reportRepository.existsPeriod(sourceType, sourceId, reportType, periodStart)) {
            throw new ServiceException("该对象在 " + periodStart + " 这个周期已有" + type.getLabel() + "，请直接编辑那一份");
        }
        // 复盘按周期判重而不是按成文日期：换个日期重写不该绕过这条规则
        if (type == ReportTypeEnum.REVIEW
                && reportRepository.existsReviewCycle(sourceType, sourceId, cycleId)) {
            throw new ServiceException("该对象本周期已有复盘报告，请直接编辑那一份");
        }
    }

    private FeOkrReport requireReport(Long id) {
        if (id == null) {
            throw new ServiceException("报告 id 不能为空");
        }
        FeOkrReport report = reportRepository.selectById(id);
        if (report == null) {
            throw new ServiceException("报告不存在或已删除");
        }
        return report;
    }

    /**
     * 源对象必须存在、且落在当前用户的数据可见范围内，并带回继承下来的归属信息。
     * <p>存在性与可见性合成一次 selectById：源对象只有主键这一条取数路径，拆成两次就是
     * 每写一份报告多打一遍数据库。判定规则与 ObjectiveApplicationService#detail、
     * RelationApplicationService#assertSourceReadable 同构（三处任一放宽就等于给写路径开后门）。
     */
    private SourceOwnership requireReadableSource(String sourceType, Long sourceId) {
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (RelationSourceTypeEnum.OBJECTIVE.getCode().equals(sourceType)) {
            FeOkrObjective objective = objectiveRepository.selectById(sourceId);
            if (objective == null) {
                throw new ServiceException("目标不存在或已删除：" + sourceId);
            }
            Long effectiveDept = objective.getDeptId() != null ? objective.getDeptId() : objective.getOwnerId();
            if (!"1".equals(objective.getIsPublic())
                    && !scope.allowsDept(effectiveDept)
                    && !scope.allowsOwner(objective.getOwnerId())) {
                throw new ServiceException("无权在该目标下写报告：超出你的数据可见范围");
            }
            return new SourceOwnership(objective.getId(), objective.getCycleId());
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(sourceId);
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除：" + sourceId);
        }
        Long effectiveDept = kr.getDeptId();
        if (effectiveDept == null && kr.getObjectiveId() != null) {
            FeOkrObjective parent = objectiveRepository.selectById(kr.getObjectiveId());
            // 公开墙目标下的 KR 对全公司可见（与 TaskLinkApplicationService 同一口径）
            if (parent != null && "1".equals(parent.getIsPublic())) {
                return new SourceOwnership(kr.getObjectiveId(), kr.getCycleId());
            }
            effectiveDept = parent == null ? null : parent.getDeptId();
        }
        if (!scope.allowsDept(effectiveDept) && !scope.allowsOwner(kr.getOwnerId())) {
            throw new ServiceException("无权在该关键结果下写报告：超出你的数据可见范围");
        }
        return new SourceOwnership(kr.getObjectiveId(), kr.getCycleId());
    }

    /**
     * 源对象不可见时的读侧断言（列表、详情、改、删都走它）。
     * <p>与 {@link #requireReadableSource} 同一套判定，区别只在它不回带归属信息 ——
     * 改/删时这些值已经在报告行上了，不必再查一次源对象。
     */
    private void assertSourceReadable(String sourceType, Long sourceId) {
        // 报告行上的 source_type 是入库前归一化过的，这里不再校验白名单，直接按 code 分流
        if (RelationSourceTypeEnum.OBJECTIVE.getCode().equals(sourceType)) {
            requireReadableSource(RelationSourceTypeEnum.OBJECTIVE.getCode(), sourceId);
            return;
        }
        requireReadableSource(RelationSourceTypeEnum.KEY_RESULT.getCode(), sourceId);
    }

    /** 从源对象继承下来的归属：目标 id + 周期 id。 */
    private record SourceOwnership(Long objectiveId, Long cycleId) {
    }
}
