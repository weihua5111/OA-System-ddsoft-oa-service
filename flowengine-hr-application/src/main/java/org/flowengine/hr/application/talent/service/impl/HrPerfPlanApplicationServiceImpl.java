package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.talent.cmd.HrPerfPlanCmd;
import org.flowengine.hr.application.talent.query.HrPerfPlanQuery;
import org.flowengine.hr.application.talent.service.HrPerfPlanApplicationService;
import org.flowengine.hr.application.talent.support.TalentRules;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfIndicator;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;
import org.flowengine.hr.domain.talent.repository.HrPerfIndicatorRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfPlanRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 绩效方案应用服务实现。
 * 20261117-chenweihua：数据门照 plan.vue resolvePlan 逐门（L219-249）——周期白名单/适用部门必选/
 * 行项目门 itemsError（指标存在不重复、权重>0 落指标区间）/权重合计门 validateWeights（raw 判定
 * 不做 round2，>2 位小数越界须拒绝）/分布门 ratiosError（等级名必填不重复、比例 0~100、合计 100
 * 同经 validateWeights）。gradeRatios JSON 整块读写（JsonBlock 已标注），等级序即分数线序 S/A/B/C/D。
 *
 * <p>create 置 draft；通用 update 仅 draft 可编辑（「仅草稿状态可编辑」）；启用/关闭动作归 T5
 * （enablePlan 启用前复核权重/分布合计——草稿可能存于校验放宽前的历史数据，R32 口径）；
 * remove 仅 draft 可删且被考核任务引用禁删（「方案「name」被 N 个考核任务引用，禁止删除」）。
 * 部门存在性不跨模块查 sys_dept（照 B0 先例，前端 map 门由 T4 选项接口承接）。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrPerfPlanApplicationService")
@RequiredArgsConstructor
public class HrPerfPlanApplicationServiceImpl implements HrPerfPlanApplicationService {

    private final HrPerfPlanRepository perfPlanRepository;
    private final HrPerfIndicatorRepository perfIndicatorRepository;
    private final HrPerfTaskRepository perfTaskRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "绩效方案不存在或已删除";
    private static final String STATUS_DRAFT = "draft";
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /** 考核周期白名单（契约 cycle union 逐字） */
    private static final List<String> CYCLES = List.of("month", "quarter", "halfYear", "year");

    @Override
    public PageResult<HrPerfPlan> page(int pageNum, int pageSize, HrPerfPlanQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrPerfPlan condition = new HrPerfPlan();
        if (query != null) {
            condition.setName(query.getName());
            condition.setCycle(query.getCycle());
            condition.setStatus(query.getStatus());
        }
        PageResult<HrPerfPlan> result = perfPlanRepository.selectPage(num, size, condition);
        // 契约 null 归一（T4 跟踪③）：processInstanceId DB null → 出参 ''（审批预留恒空，照 B2 VO 口径）
        result.getRows().forEach(this::normalizeContract);
        return result;
    }

    @Override
    public HrPerfPlan detail(Long id) {
        return normalizeContract(requireExists(id));
    }

    /** 契约 string 字段 null→'' 同型归一（只读新载实体出参处理，非共享缓存，不回写库） */
    private HrPerfPlan normalizeContract(HrPerfPlan plan) {
        if (plan.getProcessInstanceId() == null) {
            plan.setProcessInstanceId("");
        }
        return plan;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrPerfPlanCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("绩效方案信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("方案名称必填");
        }
        String cycle = requireCycle(cmd.getCycle());
        List<String> scopeDeptIds = requireScope(cmd.getScopeDeptIds());
        List<HrPerfPlanCmd.PlanItem> items = validateItems(cmd.getItems());
        List<HrPerfPlanCmd.GradeRatioRow> ratios = validateRatios(cmd.getGradeRatios());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrPerfPlan entity = new HrPerfPlan();
        entity.setName(cmd.getName().trim());
        entity.setCycle(cycle);
        entity.setScopeDeptIds(JsonUtils.toJsonString(scopeDeptIds));
        entity.setItems(JsonUtils.toJsonString(items));
        entity.setGradeRatios(JsonUtils.toJsonString(ratios));
        entity.setStatus(STATUS_DRAFT);
        // 审批预留：对接 Flowable 前恒空（DTO 空串↔null 应用层互映射）
        entity.setProcessInstanceId(null);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：留痕归调用方成对写/T5 专用端点
        return perfPlanRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrPerfPlanCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("绩效方案 id 不能为空");
        }
        HrPerfPlan exist = requireExists(cmd.getId());
        // 状态门（plan.vue resolvePlan）：仅草稿可编辑，启用后冻结防改坏任务权重快照依据
        if (!STATUS_DRAFT.equals(exist.getStatus())) {
            throw new ServiceException("仅草稿状态可编辑");
        }
        // 先读后改：合并入参与现值后全量重校数据门；不碰 status/processInstanceId
        if (cmd.getName() != null) {
            if (StringUtils.isBlank(cmd.getName())) {
                throw new ServiceException("方案名称必填");
            }
            exist.setName(cmd.getName().trim());
        }
        exist.setCycle(requireCycle(cmd.getCycle() != null ? cmd.getCycle() : exist.getCycle()));
        List<String> scopeDeptIds = requireScope(cmd.getScopeDeptIds() != null ? cmd.getScopeDeptIds() : exist.getScopeDeptIds());
        List<HrPerfPlanCmd.PlanItem> items = validateItems(cmd.getItems() != null ? cmd.getItems() : exist.getItems());
        List<HrPerfPlanCmd.GradeRatioRow> ratios = validateRatios(cmd.getGradeRatios() != null ? cmd.getGradeRatios() : exist.getGradeRatios());
        exist.setScopeDeptIds(JsonUtils.toJsonString(scopeDeptIds));
        exist.setItems(JsonUtils.toJsonString(items));
        exist.setGradeRatios(JsonUtils.toJsonString(ratios));
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (perfPlanRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的绩效方案");
        }
        // 状态门+引用禁删先于删（plan.vue removePlan）：任一越权即整批拒绝（同一事务零写入）
        for (Long id : ids) {
            HrPerfPlan exist = requireExists(id);
            if (!STATUS_DRAFT.equals(exist.getStatus())) {
                throw new ServiceException("仅草稿状态可删除");
            }
            int refs = perfTaskRepository.selectByPlanId(exist.getId()).size();
            if (refs > 0) {
                throw new ServiceException("方案「" + exist.getName() + "」被 " + refs + " 个考核任务引用，禁止删除");
            }
        }
        perfPlanRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrPerfPlan requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("绩效方案 id 不能为空");
        }
        HrPerfPlan exist = perfPlanRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private String requireCycle(String cycle) {
        if (!CYCLES.contains(cycle)) {
            throw new ServiceException("考核周期无效");
        }
        return cycle;
    }

    /** 适用部门必选门（resolvePlan「适用部门必选」；部门存在性不跨模块查，照 B0） */
    private List<String> requireScope(String scopeJson) {
        List<String> ids = parseArray(scopeJson, String.class, "适用部门必选", "适用部门须为 JSON 数组文本");
        if (ids.isEmpty()) {
            throw new ServiceException("适用部门必选");
        }
        return ids;
    }

    /**
     * 行项目门（plan.vue itemsError L187-201 + 权重合计门 L230-231）：指标存在且不重复、
     * 权重>0 有效数字且落指标区间、合计 100（validateWeights raw 判定，权重不做 round2）。
     */
    private List<HrPerfPlanCmd.PlanItem> validateItems(String itemsJson) {
        List<HrPerfPlanCmd.PlanItem> items = parseArray(itemsJson, HrPerfPlanCmd.PlanItem.class,
                "KPI 模板行项目必配", "KPI 模板行项目须为 JSON 数组文本 [{indicatorId, weight}]");
        if (items.isEmpty()) {
            throw new ServiceException("KPI 模板行项目必配");
        }
        Set<Long> seen = new HashSet<>();
        List<TalentRules.WeightItem> weights = new ArrayList<>();
        for (HrPerfPlanCmd.PlanItem row : items) {
            if (row == null || row.getIndicatorId() == null) {
                throw new ServiceException("指标不存在：（未选择）");
            }
            HrPerfIndicator indicator = perfIndicatorRepository.selectById(row.getIndicatorId());
            if (indicator == null) {
                throw new ServiceException("指标不存在：" + row.getIndicatorId());
            }
            if (!seen.add(indicator.getId())) {
                throw new ServiceException("指标重复：" + indicator.getName());
            }
            BigDecimal w = row.getWeight();
            if (w == null || w.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("指标「" + indicator.getName() + "」权重须为大于 0 的有效数字");
            }
            if (w.compareTo(indicator.getWeightMin()) < 0 || w.compareTo(indicator.getWeightMax()) > 0) {
                throw new ServiceException("指标「" + indicator.getName() + "」权重 " + plain(w)
                        + " 超出指标权重范围 " + plain(indicator.getWeightMin()) + "~" + plain(indicator.getWeightMax()));
            }
            weights.add(new TalentRules.WeightItem(w));
        }
        TalentRules.WeightCheck check = TalentRules.validateWeights(weights);
        if (!check.ok()) {
            throw new ServiceException("KPI 权重合计 " + plain(check.sum()) + "，须为 100（容差 0.01）");
        }
        return items;
    }

    /**
     * 分布门（plan.vue ratiosError L203-217）：等级名必填且不重复、比例 0~100 有效数字、
     * 合计 100（validateWeights 同口径）。等级序即分数线序（gradeOf 消费），ratio 数值不参与分数线。
     */
    private List<HrPerfPlanCmd.GradeRatioRow> validateRatios(String ratiosJson) {
        List<HrPerfPlanCmd.GradeRatioRow> ratios = parseArray(ratiosJson, HrPerfPlanCmd.GradeRatioRow.class,
                "强制分布比例必配", "强制分布比例须为 JSON 数组文本 [{grade, ratio}]");
        if (ratios.isEmpty()) {
            throw new ServiceException("强制分布比例必配");
        }
        Set<String> seen = new HashSet<>();
        List<TalentRules.WeightItem> weights = new ArrayList<>();
        for (HrPerfPlanCmd.GradeRatioRow row : ratios) {
            String grade = row == null || row.getGrade() == null ? "" : row.getGrade().trim();
            if (grade.isEmpty()) {
                throw new ServiceException("等级名称必填");
            }
            if (!seen.add(grade)) {
                throw new ServiceException("等级重复：" + grade);
            }
            BigDecimal ratio = row.getRatio();
            if (ratio == null || ratio.compareTo(BigDecimal.ZERO) < 0 || ratio.compareTo(HUNDRED) > 0) {
                throw new ServiceException("等级「" + grade + "」比例须为 0~100 的有效数字");
            }
            row.setGrade(grade);
            weights.add(new TalentRules.WeightItem(ratio));
        }
        TalentRules.WeightCheck check = TalentRules.validateWeights(weights);
        if (!check.ok()) {
            throw new ServiceException("强制分布比例合计 " + plain(check.sum()) + "，须为 100");
        }
        return ratios;
    }

    /** JSON 数组解析（空/非数组按空集返回交由必配门拒绝；结构坏串给格式提示） */
    private <T> List<T> parseArray(String json, Class<T> clazz, String emptyMessage, String badMessage) {
        if (StringUtils.isBlank(json) || !JsonUtils.isJsonArray(json)) {
            if (StringUtils.isBlank(json)) {
                throw new ServiceException(emptyMessage);
            }
            throw new ServiceException(badMessage);
        }
        List<T> rows;
        try {
            rows = JsonUtils.parseArray(json, clazz);
        } catch (Exception e) {
            throw new ServiceException(badMessage);
        }
        return rows == null ? List.of() : rows;
    }

    /** 提示文案数字展示（去尾零，与前端 number 展示口径一致：90 而非 90.00） */
    private String plain(BigDecimal n) {
        return n.stripTrailingZeros().toPlainString();
    }
}
