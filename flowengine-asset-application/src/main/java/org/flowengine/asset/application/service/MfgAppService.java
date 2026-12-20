package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.MfgBudgetItemSaveDTO;
import org.flowengine.asset.application.dto.MfgBudgetSaveDTO;
import org.flowengine.asset.application.dto.MfgOeeSaveDTO;
import org.flowengine.asset.application.dto.MfgPmSaveDTO;
import org.flowengine.asset.application.dto.MfgWoMetricSaveDTO;
import org.flowengine.asset.application.vo.F1OperationVOs.OeeSummaryVO;
import org.flowengine.asset.application.vo.F1OperationVOs.PmExecuteVO;
import org.flowengine.asset.application.vo.F1OperationVOs.ReliabilityVO;
import org.flowengine.asset.application.vo.MfgBudgetItemVO;
import org.flowengine.asset.application.vo.MfgBudgetVO;
import org.flowengine.asset.application.vo.MfgOeeRecordVO;
import org.flowengine.asset.application.vo.MfgPmPlanVO;
import org.flowengine.asset.application.vo.MfgWoMetricVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetMfgBudget;
import org.flowengine.asset.domain.model.entity.AssetMfgBudgetItem;
import org.flowengine.asset.domain.model.entity.AssetMfgOeeRecord;
import org.flowengine.asset.domain.model.entity.AssetMfgPmPlan;
import org.flowengine.asset.domain.model.entity.AssetMfgWoMetric;
import org.flowengine.asset.domain.model.query.MfgBudgetQuery;
import org.flowengine.asset.domain.model.query.MfgOeeQuery;
import org.flowengine.asset.domain.model.query.MfgPmQuery;
import org.flowengine.asset.domain.model.query.MfgWoMetricQuery;
import org.flowengine.asset.domain.model.repository.AssetMfgBudgetItemRepository;
import org.flowengine.asset.domain.model.repository.AssetMfgBudgetRepository;
import org.flowengine.asset.domain.model.repository.AssetMfgOeeRecordRepository;
import org.flowengine.asset.domain.model.repository.AssetMfgPmPlanRepository;
import org.flowengine.asset.domain.model.repository.AssetMfgWoMetricRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.asset.domain.service.MfgPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 制造赛道编排。为什么录入与计算同事务：OEE 四项效率值由引擎算出后立即落库，
 * 汇总读的是落库结果，避免「展示时才算」导致口径不一致；预算占用与明细同事务回写。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class MfgAppService {

    private static final int SCALE = 4;

    private final AssetMfgOeeRecordRepository oeeRepository;
    private final AssetMfgWoMetricRepository metricRepository;
    private final AssetMfgPmPlanRepository pmRepository;
    private final AssetMfgBudgetRepository budgetRepository;
    private final AssetMfgBudgetItemRepository budgetItemRepository;
    private final AssetLogWriter logWriter;

    // ---------- OEE ----------
    public PageResult<MfgOeeRecordVO> oeePage(AssetContext ctx, int pageNum, int pageSize, MfgOeeQuery query) {
        return F0Page.map(oeeRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::mfgOeeRecord);
    }

    public MfgOeeRecordVO oeeRecord(AssetContext ctx, MfgOeeSaveDTO dto) {
        Long assetId = AssetIds.parse(dto.assetId());
        LocalDate statDate = parseDate(dto.statDate());
        if (oeeRepository.findByAssetAndDate(ctx.tenantId(), assetId, statDate).isPresent()) {
            throw new ServiceException("[ASSET_009] 该设备当日 OEE 记录已存在");
        }
        MfgPolicy.OeeResult result = MfgPolicy.calcOee(dto.planMinutes(), dto.runMinutes(),
                dto.idealCycleSec(), dto.outputQty(), dto.defectQty());
        AssetMfgOeeRecord record = new AssetMfgOeeRecord();
        record.setTenantId(ctx.tenantId());
        record.setAssetId(assetId);
        record.setStatDate(statDate);
        record.setPlanMinutes(dto.planMinutes());
        record.setRunMinutes(dto.runMinutes());
        record.setIdealCycleSec(dto.idealCycleSec());
        record.setOutputQty(dto.outputQty());
        record.setDefectQty(dto.defectQty());
        record.setAvailability(result.availability());
        record.setPerformance(result.performance());
        record.setQuality(result.quality());
        record.setOee(result.oee());
        record.setCreateBy(ctx.userId());
        record.setCreateTime(LocalDateTime.now());
        AssetMfgOeeRecord saved = oeeRepository.save(record);
        logWriter.audit(ctx, "fe_asset_oee_record", saved.getId(), EventType.OEE_RECORDED.code(),
                Map.of(), Map.of("assetId", dto.assetId(), "statDate", dto.statDate()));
        return F1Assembler.mfgOeeRecord(saved);
    }

    public MfgOeeRecordVO oeeUpdate(AssetContext ctx, String id, MfgOeeSaveDTO dto) {
        AssetMfgOeeRecord record = oeeRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] OEE 记录不存在"));
        MfgPolicy.OeeResult result = MfgPolicy.calcOee(dto.planMinutes(), dto.runMinutes(),
                dto.idealCycleSec(), dto.outputQty(), dto.defectQty());
        record.setPlanMinutes(dto.planMinutes());
        record.setRunMinutes(dto.runMinutes());
        record.setIdealCycleSec(dto.idealCycleSec());
        record.setOutputQty(dto.outputQty());
        record.setDefectQty(dto.defectQty());
        record.setAvailability(result.availability());
        record.setPerformance(result.performance());
        record.setQuality(result.quality());
        record.setOee(result.oee());
        record.setUpdateBy(ctx.userId());
        record.setUpdateTime(LocalDateTime.now());
        AssetMfgOeeRecord saved = oeeRepository.save(record);
        logWriter.audit(ctx, "fe_asset_oee_record", saved.getId(), "EDIT", Map.of(), Map.of("oee", result.oee()));
        return F1Assembler.mfgOeeRecord(saved);
    }

    public void oeeRemove(AssetContext ctx, String id) {
        AssetMfgOeeRecord record = oeeRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] OEE 记录不存在"));
        logWriter.audit(ctx, "fe_asset_oee_record", record.getId(), "REMOVE", Map.of(), Map.of());
        record.setDelFlag("1");
        record.setUpdateBy(ctx.userId());
        record.setUpdateTime(LocalDateTime.now());
        oeeRepository.save(record);
    }

    /** 按设备/期间汇总：直接对落库记录求均值，避免展示时重算口径漂移。 */
    public OeeSummaryVO oeeSummary(AssetContext ctx, String assetId, String statDateFrom, String statDateTo) {
        Long id = AssetIds.parseOptional(assetId);
        LocalDate from = statDateFrom == null || statDateFrom.isBlank() ? null : LocalDate.parse(statDateFrom);
        LocalDate to = statDateTo == null || statDateTo.isBlank() ? null : LocalDate.parse(statDateTo);
        List<AssetMfgOeeRecord> records = oeeRepository.findByAssetBetween(ctx.tenantId(), id, from, to);
        OeeSummaryVO vo = new OeeSummaryVO();
        vo.setAssetId(assetId);
        vo.setStatDateFrom(statDateFrom);
        vo.setStatDateTo(statDateTo);
        vo.setRecordCount(records.size());
        if (!records.isEmpty()) {
            vo.setAvailability(avg(records, r -> r.getAvailability()));
            vo.setPerformance(avg(records, r -> r.getPerformance()));
            vo.setQuality(avg(records, r -> r.getQuality()));
            vo.setOee(avg(records, r -> r.getOee()));
        }
        return vo;
    }

    // ---------- 工时指标 ----------
    public PageResult<MfgWoMetricVO> metricPage(AssetContext ctx, int pageNum, int pageSize, MfgWoMetricQuery query) {
        return F0Page.map(metricRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::mfgWoMetric);
    }

    public MfgWoMetricVO metricCreate(AssetContext ctx, MfgWoMetricSaveDTO dto) {
        AssetMfgWoMetric metric = new AssetMfgWoMetric();
        metric.setTenantId(ctx.tenantId());
        metric.setWoId(dto.woId());
        metric.setAssetId(AssetIds.parseOptional(dto.assetId()));
        metric.setResponseMin(dto.responseMin());
        metric.setRepairMin(dto.repairMin());
        metric.setDowntimeMin(dto.downtimeMin());
        metric.setHangMin(dto.hangMin());
        metric.setPartsChanged(dto.partsChanged());
        metric.setStartTime(parseTime(dto.startTime()));
        metric.setFinishTime(parseTime(dto.finishTime()));
        metric.setCreateBy(ctx.userId());
        metric.setCreateTime(LocalDateTime.now());
        AssetMfgWoMetric saved = metricRepository.save(metric);
        logWriter.audit(ctx, "fe_asset_wo_metric", saved.getId(), "ADD", Map.of(), Map.of("woId", saved.getWoId()));
        return F1Assembler.mfgWoMetric(saved);
    }

    public ReliabilityVO reliability(AssetContext ctx, String assetId, String from, String to) {
        Long id = AssetIds.parseOptional(assetId);
        LocalDateTime start = parseTime(from);
        LocalDateTime end = parseTime(to);
        List<AssetMfgWoMetric> metrics = metricRepository.findByAssetBetween(ctx.tenantId(), id, start, end);
        int planMinutes = 0;
        // 工单指标无「计划分钟/运行分钟」字段：运行时长由开始-完成减去停机推导，
        // 计划分钟按停机+维修近似，保证完好率分母非零且口径可解释。
        int[][] rows = new int[metrics.size()][3];
        for (int i = 0; i < metrics.size(); i++) {
            AssetMfgWoMetric m = metrics.get(i);
            int repair = m.getRepairMin() == null ? 0 : m.getRepairMin();
            int downtime = m.getDowntimeMin() == null ? 0 : m.getDowntimeMin();
            int run = 0;
            if (m.getStartTime() != null && m.getFinishTime() != null) {
                long span = java.time.Duration.between(m.getStartTime(), m.getFinishTime()).toMinutes();
                run = (int) Math.max(0, span - downtime);
            }
            rows[i] = new int[]{run, repair, downtime};
            planMinutes += downtime + repair + run;
        }
        MfgPolicy.ReliabilityResult result = MfgPolicy.reliability(rows, planMinutes);
        ReliabilityVO vo = new ReliabilityVO();
        vo.setAssetId(assetId);
        vo.setFaultCount(metrics.size());
        vo.setMtbfHours(result.mtbfHours());
        vo.setMttrHours(result.mttrHours());
        vo.setAvailability(result.availability());
        return vo;
    }

    // ---------- 点检定修 ----------
    public PageResult<MfgPmPlanVO> pmPage(AssetContext ctx, int pageNum, int pageSize, MfgPmQuery query) {
        return F0Page.map(pmRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::mfgPmPlan);
    }

    public MfgPmPlanVO pmCreate(AssetContext ctx, MfgPmSaveDTO dto) {
        if (dto.planNo() == null || dto.planNo().isBlank()) {
            throw new ServiceException("[ASSET_001] 定修计划编号不能为空");
        }
        if (pmRepository.findByPlanNo(ctx.tenantId(), dto.planNo()).isPresent()) {
            throw new ServiceException("[ASSET_009] 定修计划编号已存在");
        }
        AssetMfgPmPlan plan = new AssetMfgPmPlan();
        plan.setTenantId(ctx.tenantId());
        plan.setPlanNo(dto.planNo());
        plan.setAssetId(AssetIds.parseOptional(dto.assetId()));
        plan.setPlanName(dto.planName());
        plan.setCycleDays(dto.cycleDays());
        plan.setNextDueDate(parseDate(dto.nextDueDate()));
        plan.setInspectItemIds(dto.inspectItemIds());
        plan.setStatus(dto.status() == null ? "ACTIVE" : dto.status());
        plan.setCreateBy(ctx.userId());
        plan.setCreateTime(LocalDateTime.now());
        AssetMfgPmPlan saved = pmRepository.save(plan);
        logWriter.audit(ctx, "fe_asset_pm_plan", saved.getId(), "ADD", Map.of(), Map.of("planNo", saved.getPlanNo()));
        return F1Assembler.mfgPmPlan(saved);
    }

    public MfgPmPlanVO pmUpdate(AssetContext ctx, String id, MfgPmSaveDTO dto) {
        AssetMfgPmPlan plan = pmRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 定修计划不存在"));
        plan.setAssetId(AssetIds.parseOptional(dto.assetId()));
        plan.setPlanName(dto.planName());
        plan.setCycleDays(dto.cycleDays());
        plan.setNextDueDate(parseDate(dto.nextDueDate()));
        plan.setInspectItemIds(dto.inspectItemIds());
        plan.setStatus(dto.status());
        plan.setUpdateBy(ctx.userId());
        plan.setUpdateTime(LocalDateTime.now());
        AssetMfgPmPlan saved = pmRepository.save(plan);
        logWriter.audit(ctx, "fe_asset_pm_plan", saved.getId(), "EDIT", Map.of(), Map.of("planNo", saved.getPlanNo()));
        return F1Assembler.mfgPmPlan(saved);
    }

    /** 执行定修：生成定修工单号并按周期回写下次到期日，避免计划重复触发。 */
    public PmExecuteVO pmExecute(AssetContext ctx, String id) {
        AssetMfgPmPlan plan = pmRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 定修计划不存在"));
        String workOrderNo = M2EventWriter.nextNo("PM");
        if (plan.getCycleDays() != null && plan.getCycleDays() > 0) {
            LocalDate base = plan.getNextDueDate() == null ? LocalDate.now() : plan.getNextDueDate();
            plan.setNextDueDate(base.plusDays(plan.getCycleDays()));
        }
        plan.setUpdateBy(ctx.userId());
        plan.setUpdateTime(LocalDateTime.now());
        pmRepository.save(plan);
        logWriter.audit(ctx, "fe_asset_pm_plan", plan.getId(), EventType.PM_EXECUTED.code(),
                Map.of(), Map.of("workOrderNo", workOrderNo));
        return new PmExecuteVO(String.valueOf(plan.getId()), workOrderNo);
    }

    // ---------- 预算 ----------
    public PageResult<MfgBudgetVO> budgetPage(AssetContext ctx, int pageNum, int pageSize, MfgBudgetQuery query) {
        return F0Page.map(budgetRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::mfgBudget);
    }

    public MfgBudgetVO budgetCreate(AssetContext ctx, MfgBudgetSaveDTO dto) {
        if (dto.budgetCode() == null || dto.budgetCode().isBlank()) {
            throw new ServiceException("[ASSET_001] 预算编码不能为空");
        }
        if (budgetRepository.findByCode(ctx.tenantId(), dto.budgetCode()).isPresent()) {
            throw new ServiceException("[ASSET_009] 预算编码已存在");
        }
        AssetMfgBudget budget = new AssetMfgBudget();
        budget.setTenantId(ctx.tenantId());
        budget.setBudgetCode(dto.budgetCode());
        budget.setBudgetName(dto.budgetName());
        budget.setFiscalYear(dto.fiscalYear());
        budget.setTotalAmount(dto.totalAmount());
        budget.setUsedAmount(BigDecimal.ZERO);
        budget.setStatus(dto.status() == null ? "ACTIVE" : dto.status());
        budget.setCreateBy(ctx.userId());
        budget.setCreateTime(LocalDateTime.now());
        AssetMfgBudget saved = budgetRepository.save(budget);
        logWriter.audit(ctx, "fe_asset_budget", saved.getId(), "ADD", Map.of(), Map.of("budgetCode", saved.getBudgetCode()));
        return F1Assembler.mfgBudget(saved);
    }

    public MfgBudgetVO budgetUpdate(AssetContext ctx, String id, MfgBudgetSaveDTO dto) {
        AssetMfgBudget budget = budgetRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 预算不存在"));
        // 总额只允许上调：下调后不得小于已占用额，否则历史占用会凭空超限。
        BigDecimal occupied = budget.getUsedAmount() == null ? BigDecimal.ZERO : budget.getUsedAmount();
        if (dto.totalAmount() == null || dto.totalAmount().compareTo(occupied) < 0) {
            throw new ServiceException("[ASSET_006] 预算总额不得小于已占用金额");
        }
        budget.setBudgetName(dto.budgetName());
        budget.setFiscalYear(dto.fiscalYear());
        budget.setTotalAmount(dto.totalAmount());
        budget.setStatus(dto.status());
        budget.setUpdateBy(ctx.userId());
        budget.setUpdateTime(LocalDateTime.now());
        AssetMfgBudget saved = budgetRepository.save(budget);
        logWriter.audit(ctx, "fe_asset_budget", saved.getId(), "EDIT", Map.of(), Map.of("budgetCode", saved.getBudgetCode()));
        return F1Assembler.mfgBudget(saved);
    }

    public List<MfgBudgetItemVO> budgetItems(AssetContext ctx, String id) {
        requireBudget(ctx, id);
        return budgetItemRepository.findByBudgetId(ctx.tenantId(), AssetIds.parse(id)).stream()
                .map(F1Assembler::mfgBudgetItem).toList();
    }

    /** 追加预算占用：校验 used+amount<=total 后，同事务写明细并回写预算占用额。 */
    public MfgBudgetItemVO budgetItemAdd(AssetContext ctx, MfgBudgetItemSaveDTO dto) {
        AssetMfgBudget budget = requireBudget(ctx, dto.budgetId());
        MfgPolicy.assertBudget(budget.getTotalAmount(), budget.getUsedAmount(), dto.amount());
        AssetMfgBudgetItem item = new AssetMfgBudgetItem();
        item.setTenantId(ctx.tenantId());
        item.setBudgetId(budget.getId());
        item.setBizType(dto.bizType());
        item.setBizId(dto.bizId());
        item.setBizName(dto.bizName());
        item.setAmount(dto.amount());
        item.setRemark(dto.remark());
        item.setCreateBy(ctx.userId());
        item.setCreateTime(LocalDateTime.now());
        AssetMfgBudgetItem saved = budgetItemRepository.save(item);
        BigDecimal used = budget.getUsedAmount() == null ? BigDecimal.ZERO : budget.getUsedAmount();
        budget.setUsedAmount(used.add(dto.amount()));
        budget.setUpdateBy(ctx.userId());
        budget.setUpdateTime(LocalDateTime.now());
        budgetRepository.save(budget);
        logWriter.audit(ctx, "fe_asset_budget_item", saved.getId(), EventType.BUDGET_OCCUPIED.code(),
                Map.of(), Map.of("budgetId", dto.budgetId(), "amount", String.valueOf(dto.amount())));
        return F1Assembler.mfgBudgetItem(saved);
    }

    // ---------- 内部 ----------
    private AssetMfgBudget requireBudget(AssetContext ctx, String id) {
        return budgetRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 预算不存在"));
    }

    private BigDecimal avg(List<AssetMfgOeeRecord> records, java.util.function.Function<AssetMfgOeeRecord, BigDecimal> getter) {
        BigDecimal sum = BigDecimal.ZERO;
        for (AssetMfgOeeRecord r : records) {
            BigDecimal value = getter.apply(r);
            if (value != null) sum = sum.add(value);
        }
        return sum.divide(BigDecimal.valueOf(records.size()), SCALE, RoundingMode.HALF_UP);
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 日期格式应为 YYYY-MM-DD：" + value);
        }
    }

    private LocalDateTime parseTime(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDateTime.parse(value);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 时间格式应为 ISO-8601：" + value);
        }
    }
}
