package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerQuotaAdjustCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaFreezeCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaOccupyCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaReleaseCmd;
import org.flowengine.partner.application.dto.PartnerQuotaIssueVO;
import org.flowengine.partner.application.dto.PartnerQuotaMetricsVO;
import org.flowengine.partner.application.service.FePartnerQuotaService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.QuotaCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.entity.FePartnerQuota;
import org.flowengine.partner.domain.entity.FePartnerQuotaChangeLog;
import org.flowengine.partner.domain.entity.FePartnerQuotaUsage;
import org.flowengine.partner.domain.query.FePartnerQuotaQuery;
import org.flowengine.partner.domain.repository.FePartnerAuthorizationRepository;
import org.flowengine.partner.domain.repository.FePartnerQuotaChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerQuotaRepository;
import org.flowengine.partner.domain.repository.FePartnerQuotaUsageRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 提货配额 X2 应用服务实现（契约 04 卷 §4.6，逐行复刻 demo quota.ts，company 档）。
 * 20261116-chenweihua：只注入 Repository 端口；配额跨分公司统一治理，无归属列、不做 scope 收敛。
 *
 * <ul>
 *   <li>占用双闸：闸一本条配额上限；闸二伙伴授信联动（所有生效配额占用合计 + 本次 ≤ 所有生效授权
 *       creditLimit 之和；授信为 0 不拦，与前端一致）。校验收集全部问题不 early-return，
 *       外壳「占用被拦截：{逐条原因}」。</li>
 *   <li>幂等：quotaId+orderNo 已占用 → 「该提货单已占用配额」（存在校验之后、其余校验之前）。</li>
 *   <li>usedAmount 只由占用/释放流水回写（scale2）；PUT 不收 usedAmount/status。</li>
 *   <li>调整/冻结写 quota_change_log 留痕（谁在什么时候从多少改到多少 / 冻结原因）。</li>
 *   <li>动作存在性文案从契约「配额不存在」；通用 CRUD 用模板「配额不存在或已删除」。</li>
 *   <li>自动编号 QUA-{年}-{countAll()+1 pad4}（并发碰撞由部分唯一索引兜底，demo 同源）。</li>
 * </ul>
 */
@Slf4j
@Service("partnerQuotaService")
@RequiredArgsConstructor
public class FePartnerQuotaServiceImpl implements FePartnerQuotaService {

    private final FePartnerQuotaRepository quotaRepository;
    private final FePartnerQuotaUsageRepository quotaUsageRepository;
    private final FePartnerQuotaChangeLogRepository quotaChangeLogRepository;
    private final FePartnerAuthorizationRepository authorizationRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "配额不存在或已删除";
    private static final String ACTION_NOT_FOUND = "配额不存在";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final Pattern PERIOD_PATTERN = Pattern.compile("\\d{4}-\\d{2}");

    @Override
    public PageResult<FePartnerQuota> page(int pageNum, int pageSize, FePartnerQuotaQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerQuotaQuery q = query == null ? new FePartnerQuotaQuery() : query;
        return quotaRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerQuota detail(Long id) {
        return requireExists(id);
    }

    @Override
    public List<FePartnerQuotaUsage> usage(Long quotaId) {
        requireExists(quotaId);
        return quotaUsageRepository.selectByQuotaId(quotaId);
    }

    @Override
    public PartnerQuotaMetricsVO metrics() {
        List<FePartnerQuota> all = quotaRepository.selectAll();
        long activeCount = 0;
        long frozenCount = 0;
        long overCount = 0;
        long warnCount = 0;
        BigDecimal usedTotalRaw = BigDecimal.ZERO;
        BigDecimal limitTotalRaw = BigDecimal.ZERO;
        Set<Long> partnerIds = new LinkedHashSet<>();
        for (FePartnerQuota q : all) {
            partnerIds.add(q.getPartnerId());
            BigDecimal ratio = QuotaCalc.usedRatioOf(q);
            if (ratio.compareTo(BigDecimal.ONE) > 0) {
                overCount++;
            }
            if ("active".equals(q.getStatus())) {
                activeCount++;
                usedTotalRaw = usedTotalRaw.add(nz(q.getUsedAmount()));
                limitTotalRaw = limitTotalRaw.add(nz(q.getLimitAmount()));
                if (ratio.compareTo(QuotaCalc.WARN_RATIO) >= 0 && ratio.compareTo(BigDecimal.ONE) <= 0) {
                    warnCount++;
                }
            }
            if ("frozen".equals(q.getStatus())) {
                frozenCount++;
            }
        }
        BigDecimal creditUsed = BigDecimal.ZERO;
        BigDecimal creditLimit = BigDecimal.ZERO;
        for (Long partnerId : partnerIds) {
            creditUsed = creditUsed.add(usedAmountOf(partnerId));
            creditLimit = creditLimit.add(creditLimitOf(partnerId));
        }
        PartnerQuotaMetricsVO vo = new PartnerQuotaMetricsVO();
        vo.setTotal(all.size());
        vo.setActiveCount(activeCount);
        vo.setFrozenCount(frozenCount);
        vo.setOverCount(overCount);
        vo.setWarnCount(warnCount);
        vo.setUsedTotal(QuotaCalc.scale1(usedTotalRaw));
        vo.setLimitTotal(QuotaCalc.scale1(limitTotalRaw));
        vo.setUsedRatio(limitTotalRaw.signum() > 0
                ? usedTotalRaw.divide(limitTotalRaw, 4, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        vo.setCreditUsed(QuotaCalc.scale1(creditUsed));
        vo.setCreditLimit(QuotaCalc.scale1(creditLimit));
        return vo;
    }

    @Override
    public List<PartnerQuotaIssueVO> issues() {
        List<PartnerQuotaIssueVO> result = new ArrayList<>();
        for (FePartnerQuota q : quotaRepository.selectAll()) {
            List<String> issues = QuotaCalc.issuesOf(q);
            if (!issues.isEmpty()) {
                PartnerQuotaIssueVO vo = new PartnerQuotaIssueVO();
                vo.setQuotaId(q.getId());
                vo.setIssues(issues);
                result.add(vo);
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(PartnerQuotaCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("配额信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (cmd.getPartnerId() == null) {
            issues.add("请选择提货伙伴");
        }
        if (StringUtils.isBlank(cmd.getRegion())) {
            issues.add("请选择提货区域");
        }
        if (StringUtils.isBlank(cmd.getLine())) {
            issues.add("请选择提货产品线");
        }
        String period = cmd.getPeriod() == null ? "" : cmd.getPeriod().trim();
        if (StringUtils.isBlank(period)) {
            issues.add("请选择提货期间");
        } else if (!PERIOD_PATTERN.matcher(period).matches()) {
            issues.add("提货期间格式应为 YYYY-MM");
        }
        BigDecimal limit = cmd.getLimitAmount();
        if (limit == null || limit.signum() < 0) {
            issues.add("配额上限不能为负数");
        }
        String region = cmd.getRegion() == null ? "" : cmd.getRegion().trim();
        String line = cmd.getLine() == null ? "" : cmd.getLine().trim();
        if (cmd.getPartnerId() != null && StringUtils.isNotBlank(region)
                && StringUtils.isNotBlank(line) && PERIOD_PATTERN.matcher(period).matches()
                && quotaRepository.countByDim(cmd.getPartnerId(), region, line, period) > 0) {
            issues.add("该伙伴在此区域、产品线、期间已有配额记录");
        }
        String quotaNo = cmd.getQuotaNo() == null ? "" : cmd.getQuotaNo().trim();
        if (StringUtils.isNotBlank(quotaNo) && quotaRepository.countByQuotaNo(quotaNo) > 0) {
            issues.add("配额编号 " + quotaNo + " 已存在");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("新建配额被拦截：" + String.join("；", issues));
        }
        if (StringUtils.isBlank(quotaNo)) {
            quotaNo = "QUA-" + Year.now().getValue() + "-"
                    + String.format("%04d", quotaRepository.countAll() + 1);
        }

        FePartnerQuota entity = new FePartnerQuota();
        entity.setQuotaNo(quotaNo);
        entity.setPartnerId(cmd.getPartnerId());
        entity.setRegion(region);
        entity.setLine(line);
        entity.setPeriod(period);
        entity.setLimitAmount(limit);
        entity.setUsedAmount(BigDecimal.ZERO);
        entity.setStatus("active");
        entity.setUpdatedBy(PartnerAudit.nickName());
        entity.setUpdatedAt(LocalDate.now().format(DATE));
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        stampCreate(entity);
        quotaRepository.insert(entity);
        return quotaNo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerQuotaCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("配额 id 不能为空");
        }
        FePartnerQuota entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        // 编号变更查重（排除自身：编号未变不查）
        if (cmd.getQuotaNo() != null) {
            String quotaNo = cmd.getQuotaNo().trim();
            requireText(quotaNo, "配额编号为必填项");
            if (!quotaNo.equals(entity.getQuotaNo()) && quotaRepository.countByQuotaNo(quotaNo) > 0) {
                throw new ServiceException("配额编号 " + quotaNo + " 已存在");
            }
            entity.setQuotaNo(quotaNo);
        }
        // 四维变更查重（排除自身：四维未变不查；partnerId 不可改）
        String region = cmd.getRegion() != null ? cmd.getRegion().trim() : entity.getRegion();
        String line = cmd.getLine() != null ? cmd.getLine().trim() : entity.getLine();
        String period = entity.getPeriod();
        if (cmd.getPeriod() != null) {
            period = cmd.getPeriod().trim();
            if (StringUtils.isBlank(period)) {
                throw new ServiceException("请选择提货期间");
            }
            if (!PERIOD_PATTERN.matcher(period).matches()) {
                throw new ServiceException("提货期间格式应为 YYYY-MM");
            }
        }
        if (cmd.getRegion() != null) {
            requireText(region, "请选择提货区域");
        }
        if (cmd.getLine() != null) {
            requireText(line, "请选择提货产品线");
        }
        boolean dimChanged = !region.equals(entity.getRegion()) || !line.equals(entity.getLine())
                || !period.equals(entity.getPeriod());
        if (dimChanged && quotaRepository.countByDim(entity.getPartnerId(), region, line, period) > 0) {
            throw new ServiceException("该伙伴在此区域、产品线、期间已有配额记录");
        }
        entity.setRegion(region);
        entity.setLine(line);
        entity.setPeriod(period);
        // 上限变更走 adjust 同守卫 + 留痕
        if (cmd.getLimitAmount() != null) {
            BigDecimal newLimit = cmd.getLimitAmount();
            if (newLimit.signum() < 0) {
                throw new ServiceException("配额上限不能为负数");
            }
            BigDecimal used = nz(entity.getUsedAmount());
            if (newLimit.compareTo(used) < 0) {
                throw new ServiceException("配额上限不能低于已占用 " + QuotaCalc.plain(used) + " 万元");
            }
            if (newLimit.compareTo(nz(entity.getLimitAmount())) != 0) {
                writeChangeLog(entity.getId(), "adjust", entity.getLimitAmount(), newLimit, null);
            }
            entity.setLimitAmount(newLimit);
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        entity.setUpdatedBy(PartnerAudit.nickName());
        entity.setUpdatedAt(LocalDate.now().format(DATE));
        stampUpdate(entity);
        if (quotaRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的配额");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        quotaRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String occupy(PartnerQuotaOccupyCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("占用信息不能为空");
        }
        FePartnerQuota q = requireQuota(cmd.getQuotaId());
        String orderNo = cmd.getOrderNo() == null ? "" : cmd.getOrderNo().trim();
        // 幂等（存在之后、其余校验之前）：同一提货单号不得重复累加
        if (StringUtils.isNotBlank(orderNo) && quotaUsageRepository.countOccupy(q.getId(), orderNo) > 0) {
            throw new ServiceException("该提货单已占用配额");
        }
        BigDecimal amount = cmd.getAmount();
        BigDecimal used = nz(q.getUsedAmount());
        BigDecimal limit = nz(q.getLimitAmount());
        List<String> issues = new ArrayList<>();
        if (StringUtils.isBlank(orderNo)) {
            issues.add("请填写提货单号");
        }
        if (amount == null || amount.signum() <= 0) {
            issues.add("占用金额必须大于 0");
        }
        if ("frozen".equals(q.getStatus())) {
            issues.add("配额已冻结，不可占用");
        }
        if ("expired".equals(q.getStatus())) {
            issues.add("配额期间已过期，不可占用");
        }
        if ("closed".equals(q.getStatus())) {
            issues.add("配额期间已结束，不可占用");
        }
        if (limit.signum() <= 0) {
            issues.add("零配额，不可提货");
        }
        if (amount != null) {
            // 闸一：占用后不得超过本条配额上限
            if (used.add(amount).compareTo(limit) > 0) {
                issues.add("占用后将达 " + QuotaCalc.fmt1(used.add(amount))
                        + " 万元，超过配额上限 " + QuotaCalc.plain(limit) + " 万元");
            }
            // 闸二（信用联动）：授信为 0 不拦（与前端一致）
            BigDecimal credit = creditLimitOf(q.getPartnerId());
            BigDecimal partnerUsed = usedAmountOf(q.getPartnerId());
            if (credit.signum() > 0 && partnerUsed.add(amount).compareTo(credit) > 0) {
                issues.add("占用后将达 " + QuotaCalc.fmt1(partnerUsed.add(amount))
                        + " 万元，超过该伙伴授信额度 " + QuotaCalc.plain(credit) + " 万元");
            }
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("占用被拦截：" + String.join("；", issues));
        }

        q.setUsedAmount(QuotaCalc.scale2(used.add(amount)));
        q.setUpdatedAt(LocalDate.now().format(DATE));
        stampUpdate(q);
        if (quotaRepository.update(q) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        writeUsage(q.getId(), "occupy", amount, orderNo, null);
        return "已占用「" + partnerName(q.getPartnerId()) + "」配额 " + QuotaCalc.plain(amount)
                + " 万元（" + q.getQuotaNo() + "）";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String release(PartnerQuotaReleaseCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("释放信息不能为空");
        }
        FePartnerQuota q = requireQuota(cmd.getQuotaId());
        String orderNo = cmd.getOrderNo() == null ? "" : cmd.getOrderNo().trim();
        String reason = cmd.getReason() == null ? "" : cmd.getReason().trim();
        BigDecimal amount = cmd.getAmount();
        BigDecimal used = nz(q.getUsedAmount());
        List<String> issues = new ArrayList<>();
        if (StringUtils.isBlank(orderNo)) {
            issues.add("请填写关联单号");
        }
        if (StringUtils.isBlank(reason)) {
            issues.add("请填写释放原因");
        }
        if (amount == null || amount.signum() <= 0) {
            issues.add("释放金额必须大于 0");
        }
        if (amount != null && amount.compareTo(used) > 0) {
            issues.add("释放 " + QuotaCalc.plain(amount) + " 万元超过已占用 " + QuotaCalc.plain(used) + " 万元");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("释放被拦截：" + String.join("；", issues));
        }

        q.setUsedAmount(QuotaCalc.scale2(used.subtract(amount)));
        q.setUpdatedAt(LocalDate.now().format(DATE));
        stampUpdate(q);
        if (quotaRepository.update(q) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        writeUsage(q.getId(), "release", amount, orderNo, reason);
        return "已释放「" + partnerName(q.getPartnerId()) + "」配额 " + QuotaCalc.plain(amount)
                + " 万元（" + q.getQuotaNo() + "）";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String adjust(PartnerQuotaAdjustCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("调整信息不能为空");
        }
        FePartnerQuota q = requireQuota(cmd.getQuotaId());
        BigDecimal newLimit = cmd.getNewLimit();
        if (newLimit == null || newLimit.signum() < 0) {
            throw new ServiceException("配额上限不能为负数");
        }
        BigDecimal used = nz(q.getUsedAmount());
        if (newLimit.compareTo(used) < 0) {
            throw new ServiceException("配额上限不能低于已占用 " + QuotaCalc.plain(used) + " 万元");
        }
        BigDecimal oldLimit = q.getLimitAmount();
        q.setLimitAmount(newLimit);
        q.setUpdatedAt(LocalDate.now().format(DATE));
        stampUpdate(q);
        if (quotaRepository.update(q) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        writeChangeLog(q.getId(), "adjust", oldLimit, newLimit, null);
        return "配额上限已调整为 " + QuotaCalc.plain(newLimit) + " 万元";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String freeze(PartnerQuotaFreezeCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("冻结信息不能为空");
        }
        FePartnerQuota q = requireQuota(cmd.getQuotaId());
        if (cmd.getFrozen() == null) {
            throw new ServiceException("冻结参数不能为空");
        }
        boolean frozen = cmd.getFrozen();
        if (frozen) {
            if (StringUtils.isBlank(cmd.getReason())) {
                throw new ServiceException("请填写冻结原因");
            }
            if ("expired".equals(q.getStatus()) || "closed".equals(q.getStatus())) {
                throw new ServiceException("该配额已过期或已结束，不能冻结");
            }
        }
        q.setStatus(frozen ? "frozen" : "active");
        q.setUpdatedAt(LocalDate.now().format(DATE));
        stampUpdate(q);
        if (quotaRepository.update(q) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        writeChangeLog(q.getId(), frozen ? "freeze" : "unfreeze", null, null, cmd.getReason());
        return frozen ? "配额已冻结" : "配额已解冻";
    }

    // ==================== 私有辅助 ====================

    /** 伙伴授信额度合计：所有生效（active）授权的 creditLimit 之和（实时，不读台账） */
    private BigDecimal creditLimitOf(Long partnerId) {
        BigDecimal sum = BigDecimal.ZERO;
        for (FePartnerAuthorization a : authorizationRepository.selectByPartnerId(partnerId)) {
            if ("active".equals(a.getStatus())) {
                sum = sum.add(nz(a.getCreditLimit()));
            }
        }
        return sum;
    }

    /** 伙伴在所有生效配额上的已占用合计（万元） */
    private BigDecimal usedAmountOf(Long partnerId) {
        BigDecimal sum = BigDecimal.ZERO;
        for (FePartnerQuota q : quotaRepository.selectByPartnerId(partnerId)) {
            if ("active".equals(q.getStatus())) {
                sum = sum.add(nz(q.getUsedAmount()));
            }
        }
        return sum;
    }

    /** 伙伴展示名（主档 shortName，兜底「—」，demo 同源） */
    private String partnerName(Long partnerId) {
        FePartner partner = partnerRepository.selectById(partnerId);
        if (partner != null && StringUtils.isNotBlank(partner.getShortName())) {
            return partner.getShortName();
        }
        return "—";
    }

    private void writeUsage(Long quotaId, String type, BigDecimal amount, String orderNo, String reason) {
        FePartnerQuotaUsage usage = new FePartnerQuotaUsage();
        usage.setQuotaId(quotaId);
        usage.setType(type);
        usage.setAmount(amount);
        usage.setOrderNo(orderNo);
        usage.setReason(reason);
        usage.setOperator(PartnerAudit.nickName());
        usage.setOccurAt(LocalDate.now().format(DATE));
        usage.setVersion(1);
        usage.setDelFlag(FLAG_OFF);
        usage.setCreateBy(PartnerAudit.username());
        usage.setCreateTime(LocalDateTime.now());
        usage.setUpdateBy(PartnerAudit.username());
        usage.setUpdateTime(LocalDateTime.now());
        quotaUsageRepository.insert(usage);
    }

    private void writeChangeLog(Long quotaId, String changeType, BigDecimal fromLimit, BigDecimal toLimit, String reason) {
        FePartnerQuotaChangeLog changeLog = new FePartnerQuotaChangeLog();
        changeLog.setQuotaId(quotaId);
        changeLog.setChangeType(changeType);
        changeLog.setFromLimit(fromLimit);
        changeLog.setToLimit(toLimit);
        changeLog.setReason(reason);
        changeLog.setOperator(PartnerAudit.nickName());
        changeLog.setOccurAt(LocalDate.now().format(DATE));
        changeLog.setVersion(1);
        changeLog.setDelFlag(FLAG_OFF);
        changeLog.setCreateBy(PartnerAudit.username());
        changeLog.setCreateTime(LocalDateTime.now());
        changeLog.setUpdateBy(PartnerAudit.username());
        changeLog.setUpdateTime(LocalDateTime.now());
        quotaChangeLogRepository.insert(changeLog);
    }

    /** 通用 CRUD 存在性（模板文案） */
    private FePartnerQuota requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("配额 id 不能为空");
        }
        FePartnerQuota entity = quotaRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return entity;
    }

    /** 动作存在性（契约 §4.6 文案「配额不存在」） */
    private FePartnerQuota requireQuota(Long id) {
        FePartnerQuota entity = id == null ? null : quotaRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(ACTION_NOT_FOUND);
        }
        return entity;
    }

    private void requireText(String value, String message) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(message);
        }
    }

    private void assertVersion(Integer current, Integer incoming) {
        if (incoming == null || !incoming.equals(current)) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(int pageSize) {
        int size = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private void stampCreate(FePartnerQuota e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerQuota e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}