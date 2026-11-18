package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.talent.cmd.HrPerfPlanCmd;
import org.flowengine.hr.application.talent.cmd.HrPerfTaskCmd;
import org.flowengine.hr.application.talent.query.HrPerfTaskQuery;
import org.flowengine.hr.application.talent.service.HrPerfTaskApplicationService;
import org.flowengine.hr.application.talent.support.TalentRules;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.talent.entity.HrPerfIndicator;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.flowengine.hr.domain.talent.repository.HrPerfIndicatorRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfPlanRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 绩效任务应用服务实现。
 * 20261117-chenweihua：create=单人生成，门照 task.vue saveGenerate/generateTargets（L186-243）——
 * 仅启用中方案可生成、权重合计须合格（validateWeights raw 判定）防带病方案产出任务、周期格式随方案
 * cycle（CYCLE_FMT：month→YYYY-MM/quarter→YYYY-Qn/halfYear→YYYY-Hn/year→YYYY）、员工在职且落方案
 * 适用部门（scopedEmployees 口径）、同方案同期间同人去重（前端批量幂等跳过，服务端单笔拒绝）；
 * items 取方案权重快照 target=100/actual=0/score=0（generateTargets 逐字），selfScore/managerScore=0、
 * grade 空串、status=pending、okrRef 缺省 OKR-{userId}-{period}。
 *
 * <p>update 评分门状态机（resolveScore L319-352 + calibration.vue saveCalibrate）：
 * pending→selfDone 自评（selfScore 0~100）/ selfDone→managerDone 上级评（managerScore 0~100，
 * grade 由 TalentRules.gradeOf 派生）/ managerDone→calibrated 校准定级（等级限方案 gradeRatios 等级集）；
 * items 按真源快照行合并（权重以快照为准防漂移，缺行 null 被数据门拦——I1 口径）；
 * calibrated→confirmed 结果确认联动（员工投影系数/调薪建议）归 T5 confirmPerf 专用端点，通用 update 拒绝；
 * 同状态仅 remark/okrRef 可改（评分/明细冻结）；planId/userId/period 不可迁移（照 B0 防护）。
 * 20261117-chenweihua 修复轮 R1（Important-2）：calibrated/confirmed 终态任务通用 update 全冻结
 * （含同状态 remark/okrRef 分支）——终态是档案系数与调薪建议依据，前端无编辑入口，防绕过漂移。
 * remove 已校准/已确认任务禁删（档案与调薪建议依据；前端无删除入口，保守守卫备案见报告）。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrPerfTaskApplicationService")
@RequiredArgsConstructor
public class HrPerfTaskApplicationServiceImpl implements HrPerfTaskApplicationService {

    private final HrPerfTaskRepository perfTaskRepository;
    private final HrPerfPlanRepository perfPlanRepository;
    private final HrPerfIndicatorRepository perfIndicatorRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "考核任务不存在或已删除";
    private static final String STATUS_PENDING = "pending";
    private static final String STATUS_SELF_DONE = "selfDone";
    private static final String STATUS_MANAGER_DONE = "managerDone";
    private static final String STATUS_CALIBRATED = "calibrated";
    private static final String STATUS_CONFIRMED = "confirmed";
    private static final List<String> STATUSES =
            List.of(STATUS_PENDING, STATUS_SELF_DONE, STATUS_MANAGER_DONE, STATUS_CALIBRATED, STATUS_CONFIRMED);
    private static final String STATUS_REGULAR = "regular";
    private static final String STATUS_PROBATION = "probation";
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /** 周期格式门（task.vue CYCLE_FMT L109-114 逐字：re+hint） */
    private static final Map<String, String[]> CYCLE_FMT = Map.of(
            "month", new String[]{"^\\d{4}-(0[1-9]|1[0-2])$", "YYYY-MM"},
            "quarter", new String[]{"^\\d{4}-Q[1-4]$", "YYYY-Qn"},
            "halfYear", new String[]{"^\\d{4}-H[12]$", "YYYY-Hn"},
            "year", new String[]{"^\\d{4}$", "YYYY"});

    @Override
    public PageResult<HrPerfTask> page(int pageNum, int pageSize, HrPerfTaskQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrPerfTask condition = new HrPerfTask();
        if (query != null) {
            condition.setPlanId(query.getPlanId());
            condition.setUserId(query.getUserId());
            condition.setPeriod(query.getPeriod());
            condition.setGrade(query.getGrade());
            condition.setStatus(query.getStatus());
        }
        return perfTaskRepository.selectPage(num, size, condition);
    }

    @Override
    public HrPerfTask detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrPerfTaskCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("考核任务信息不能为空");
        }
        if (cmd.getPlanId() == null) {
            throw new ServiceException("请选择考核方案");
        }
        HrPerfPlan plan = perfPlanRepository.selectById(cmd.getPlanId());
        if (plan == null) {
            throw new ServiceException("考核方案不存在");
        }
        // 状态/数据门先于写（R32）：仅启用中方案可生成；权重合计须合格防带病方案产出任务
        if (!"active".equals(plan.getStatus())) {
            throw new ServiceException("仅启用中方案可生成任务");
        }
        List<HrPerfPlanCmd.PlanItem> planItems = parsePlanItems(plan.getItems());
        List<TalentRules.WeightItem> weights = new ArrayList<>();
        for (HrPerfPlanCmd.PlanItem item : planItems) {
            weights.add(new TalentRules.WeightItem(item.getWeight()));
        }
        TalentRules.WeightCheck check = TalentRules.validateWeights(weights);
        if (!check.ok()) {
            throw new ServiceException("权重合计 " + plain(check.sum()) + "，须为 100 才能生成任务");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        // scopedEmployees 口径：在职（regular/probation）且落方案适用部门
        HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(cmd.getUserId());
        if (emp == null || (!STATUS_REGULAR.equals(emp.getEmpStatus()) && !STATUS_PROBATION.equals(emp.getEmpStatus()))) {
            throw new ServiceException("员工不存在或不在职");
        }
        if (!parseScope(plan.getScopeDeptIds()).contains(String.valueOf(emp.getDeptId()))) {
            throw new ServiceException("员工不在方案适用部门范围");
        }
        String period = requirePeriod(cmd.getPeriod(), plan.getCycle());
        // 同方案同期间同人去重（前端批量幂等跳过；服务端单笔 create 拒绝重复生成）
        for (HrPerfTask t : perfTaskRepository.selectByPlanId(plan.getId())) {
            if (period.equals(t.getPeriod()) && cmd.getUserId().equals(t.getUserId())) {
                throw new ServiceException("该员工本周期任务已存在，请勿重复生成");
            }
        }
        // items 取方案权重快照（generateTargets：target=100/actual=0/score=0，防客户端漂移）
        List<HrPerfTaskCmd.TaskItem> items = new ArrayList<>();
        for (HrPerfPlanCmd.PlanItem pi : planItems) {
            HrPerfTaskCmd.TaskItem row = new HrPerfTaskCmd.TaskItem();
            row.setIndicatorId(pi.getIndicatorId());
            row.setTarget(HUNDRED);
            row.setActual(BigDecimal.ZERO);
            row.setScore(BigDecimal.ZERO);
            row.setWeight(pi.getWeight());
            items.add(row);
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrPerfTask entity = new HrPerfTask();
        entity.setPlanId(plan.getId());
        entity.setUserId(cmd.getUserId());
        entity.setPeriod(period);
        entity.setItems(JsonUtils.toJsonString(items));
        entity.setSelfScore(BigDecimal.ZERO);
        entity.setManagerScore(BigDecimal.ZERO);
        // 未评 grade 空串原样存取不转 null（schema COMMENT 口径）
        entity.setGrade("");
        entity.setStatus(STATUS_PENDING);
        entity.setOkrRef(StringUtils.isNotBlank(cmd.getOkrRef()) ? cmd.getOkrRef().trim()
                : "OKR-" + cmd.getUserId() + "-" + period);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：留痕归调用方成对写/T5 专用端点
        return perfTaskRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrPerfTaskCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("考核任务 id 不能为空");
        }
        HrPerfTask exist = requireExists(cmd.getId());
        String target = StringUtils.isNotBlank(cmd.getStatus()) ? cmd.getStatus() : exist.getStatus();
        if (!STATUSES.contains(target)) {
            throw new ServiceException("绩效任务状态非法，应为 pending/selfDone/managerDone/calibrated/confirmed");
        }
        // 20261117-chenweihua 修复轮 R1（Important-2）：终态冻结先于一切分支——calibrated/confirmed
        // 是档案系数与调薪建议依据（前端无编辑入口），同状态 remark/okrRef 分支也不放行，防依据漂移
        if (STATUS_CALIBRATED.equals(exist.getStatus()) || STATUS_CONFIRMED.equals(exist.getStatus())) {
            throw new ServiceException("绩效任务已校准/确认，不可编辑");
        }
        // 先读后改：不碰 planId/userId/period（归属三元组不可迁移，照 B0 防护）
        if (target.equals(exist.getStatus())) {
            // 同状态：仅 remark/okrRef 可改（评分/明细/等级冻结，评分必须走状态门分支）
            if (cmd.getOkrRef() != null) {
                exist.setOkrRef(cmd.getOkrRef());
            }
        } else if (STATUS_SELF_DONE.equals(target)) {
            // 自评门（resolveScore：仅待自评任务可自评）
            if (!STATUS_PENDING.equals(exist.getStatus())) {
                throw new ServiceException("仅待自评任务可自评");
            }
            BigDecimal selfScore = requireScore(cmd.getSelfScore(), "自评分须为 0~100 的有效数字");
            exist.setItems(mergeAndValidateItems(exist.getItems(), cmd.getItems()));
            exist.setSelfScore(selfScore);
            exist.setStatus(STATUS_SELF_DONE);
        } else if (STATUS_MANAGER_DONE.equals(target)) {
            // 上级评门（resolveScore：仅待上级评任务可上级评；grade 由 gradeOf 派生）
            if (!STATUS_SELF_DONE.equals(exist.getStatus())) {
                throw new ServiceException("仅待上级评任务可上级评");
            }
            BigDecimal managerScore = requireScore(cmd.getManagerScore(), "上级评分须为 0~100 的有效数字");
            HrPerfPlan plan = perfPlanRepository.selectById(exist.getPlanId());
            if (plan == null) {
                throw new ServiceException("考核方案不存在");
            }
            exist.setItems(mergeAndValidateItems(exist.getItems(), cmd.getItems()));
            exist.setManagerScore(managerScore);
            exist.setGrade(TalentRules.gradeOf(managerScore, parseRatios(plan.getGradeRatios())));
            exist.setStatus(STATUS_MANAGER_DONE);
        } else if (STATUS_CALIBRATED.equals(target)) {
            // 校准定级门（calibration.vue saveCalibrate：仅待校准任务可校准；等级限方案等级集防臆造）
            if (!STATUS_MANAGER_DONE.equals(exist.getStatus())) {
                throw new ServiceException("仅待校准任务可校准");
            }
            HrPerfPlan plan = perfPlanRepository.selectById(exist.getPlanId());
            if (plan == null || !gradeInPlan(plan, cmd.getGrade())) {
                throw new ServiceException("校准等级无效");
            }
            exist.setGrade(cmd.getGrade());
            exist.setStatus(STATUS_CALIBRATED);
        } else if (STATUS_CONFIRMED.equals(target)) {
            // 结果确认联动（员工投影系数/调薪建议/changeLog）归 T5 confirmPerf 专用端点——
            // 通用 CRUD 无副作用红线：只改状态不落联动会造成档案/薪酬建议失配，拒绝
            throw new ServiceException("结果确认请走绩效确认流程（联动由服务端承接）");
        } else {
            // 其余组合（回退/跨级）一律拒绝：状态机只进不退
            throw new ServiceException("绩效任务状态流转非法");
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (perfTaskRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的考核任务");
        }
        // 保守守卫（前端无任务删除入口，本层备案）：已校准/已确认任务是档案系数与调薪建议依据，禁删
        for (Long id : ids) {
            HrPerfTask exist = requireExists(id);
            if (STATUS_CALIBRATED.equals(exist.getStatus()) || STATUS_CONFIRMED.equals(exist.getStatus())) {
                throw new ServiceException("已校准或已确认的绩效任务禁止删除");
            }
        }
        perfTaskRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrPerfTask requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("考核任务 id 不能为空");
        }
        HrPerfTask exist = perfTaskRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 周期门（saveGenerate：必填 + 格式随方案 cycle，CYCLE_FMT 逐字） */
    private String requirePeriod(String raw, String cycle) {
        String period = raw == null ? "" : raw.trim();
        if (period.isEmpty()) {
            throw new ServiceException("考核周期必填");
        }
        String[] fmt = CYCLE_FMT.get(cycle);
        if (fmt == null || !period.matches(fmt[0])) {
            throw new ServiceException("考核周期格式须为 " + (fmt == null ? "有效周期" : fmt[1]));
        }
        return period;
    }

    /** 登记分门（scoreError L312-313：null 先拦防 Number(null)=0 伪装合法，0~100） */
    private BigDecimal requireScore(BigDecimal score, String message) {
        if (score == null || score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(HUNDRED) > 0) {
            throw new ServiceException(message);
        }
        return score;
    }

    /**
     * 明细合并+数据门（resolveScore L330-341 + scoreError L296-310）：按真源快照行构造，
     * 权重以快照为准防漂移；入参缺行 target/actual/score 为 null 被门拦（I1 零写入）；
     * 目标/实际非负有效数字、得分 0~100。
     */
    private String mergeAndValidateItems(String snapshotJson, String inputJson) {
        List<HrPerfTaskCmd.TaskItem> snapshot = parseTaskItems(snapshotJson);
        Map<Long, HrPerfTaskCmd.TaskItem> input = new HashMap<>();
        if (StringUtils.isNotBlank(inputJson) && JsonUtils.isJsonArray(inputJson)) {
            List<HrPerfTaskCmd.TaskItem> rows = JsonUtils.parseArray(inputJson, HrPerfTaskCmd.TaskItem.class);
            if (rows != null) {
                for (HrPerfTaskCmd.TaskItem row : rows) {
                    if (row != null && row.getIndicatorId() != null) {
                        input.put(row.getIndicatorId(), row);
                    }
                }
            }
        }
        List<HrPerfTaskCmd.TaskItem> merged = new ArrayList<>();
        for (HrPerfTaskCmd.TaskItem base : snapshot) {
            HrPerfTaskCmd.TaskItem in = input.get(base.getIndicatorId());
            HrPerfTaskCmd.TaskItem row = new HrPerfTaskCmd.TaskItem();
            row.setIndicatorId(base.getIndicatorId());
            row.setTarget(in == null ? null : in.getTarget());
            row.setActual(in == null ? null : in.getActual());
            row.setScore(in == null ? null : in.getScore());
            // 权重以真源快照为准（防客户端漂移）
            row.setWeight(base.getWeight());
            String name = indicatorName(base.getIndicatorId());
            if (row.getTarget() == null || row.getTarget().compareTo(BigDecimal.ZERO) < 0
                    || row.getActual() == null || row.getActual().compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("指标「" + name + "」目标/实际值须为非负有效数字");
            }
            if (row.getScore() == null || row.getScore().compareTo(BigDecimal.ZERO) < 0
                    || row.getScore().compareTo(HUNDRED) > 0) {
                throw new ServiceException("指标「" + name + "」得分须为 0~100 的有效数字");
            }
            merged.add(row);
        }
        return JsonUtils.toJsonString(merged);
    }

    private String indicatorName(Long indicatorId) {
        HrPerfIndicator indicator = indicatorId == null ? null : perfIndicatorRepository.selectById(indicatorId);
        return indicator == null ? String.valueOf(indicatorId) : indicator.getName();
    }

    /** 校准等级限方案 gradeRatios 等级集（saveCalibrate：!plan || !some 同文案「校准等级无效」） */
    private boolean gradeInPlan(HrPerfPlan plan, String grade) {
        if (StringUtils.isBlank(grade)) {
            return false;
        }
        for (TalentRules.GradeRatio r : parseRatios(plan.getGradeRatios())) {
            if (grade.equals(r.grade())) {
                return true;
            }
        }
        return false;
    }

    private List<HrPerfPlanCmd.PlanItem> parsePlanItems(String json) {
        if (StringUtils.isBlank(json) || !JsonUtils.isJsonArray(json)) {
            return List.of();
        }
        List<HrPerfPlanCmd.PlanItem> rows = JsonUtils.parseArray(json, HrPerfPlanCmd.PlanItem.class);
        return rows == null ? List.of() : rows;
    }

    private List<HrPerfTaskCmd.TaskItem> parseTaskItems(String json) {
        if (StringUtils.isBlank(json) || !JsonUtils.isJsonArray(json)) {
            return List.of();
        }
        List<HrPerfTaskCmd.TaskItem> rows = JsonUtils.parseArray(json, HrPerfTaskCmd.TaskItem.class);
        return rows == null ? List.of() : rows;
    }

    private List<TalentRules.GradeRatio> parseRatios(String json) {
        List<TalentRules.GradeRatio> ratios = new ArrayList<>();
        if (StringUtils.isBlank(json) || !JsonUtils.isJsonArray(json)) {
            return ratios;
        }
        List<HrPerfPlanCmd.GradeRatioRow> rows = JsonUtils.parseArray(json, HrPerfPlanCmd.GradeRatioRow.class);
        if (rows != null) {
            for (HrPerfPlanCmd.GradeRatioRow row : rows) {
                if (row != null) {
                    ratios.add(new TalentRules.GradeRatio(row.getGrade(), row.getRatio()));
                }
            }
        }
        return ratios;
    }

    private List<String> parseScope(String json) {
        if (StringUtils.isBlank(json) || !JsonUtils.isJsonArray(json)) {
            return List.of();
        }
        List<String> ids = JsonUtils.parseArray(json, String.class);
        return ids == null ? List.of() : ids;
    }

    /** 提示文案数字展示（去尾零，与前端 number 展示口径一致） */
    private String plain(BigDecimal n) {
        return n.stripTrailingZeros().toPlainString();
    }
}
