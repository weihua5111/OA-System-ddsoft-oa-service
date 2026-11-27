package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.talent.cmd.HrPerfIndicatorCmd;
import org.flowengine.hr.application.talent.cmd.HrPerfPlanCmd;
import org.flowengine.hr.application.talent.query.HrPerfIndicatorQuery;
import org.flowengine.hr.application.talent.service.HrPerfIndicatorApplicationService;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfIndicator;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;
import org.flowengine.hr.domain.talent.repository.HrPerfIndicatorRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 绩效指标应用服务实现。
 * 20261117-chenweihua：字段门照 indicator.vue indicatorFieldsError（来源白名单 manual/system/okr、
 * 名称全库唯一排除自身、权重范围 0~100 有效数字且上限>0、下限≤上限）。
 * remove 被考核方案引用禁删（removeIndicator：「指标「name」被 N 个方案引用，禁止删除」——
 * 删掉会让方案 KPI 模板失去指标依据，salary-structure 引用禁删先例）；引用计数扫描方案 items
 * JSON 整块（仓储无指标维度过滤，演示量级方案数；不改仓储——需求说明禁改）。
 *
 * <p>指标权重和=100 校验（TalentRules.validateWeights）消费于 perfPlan 行项目引用侧
 * （指标本身只有 weightMin/weightMax 区间，无合计语义——需求说明措辞以冻结 DTO 为准）。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrPerfIndicatorApplicationService")
@RequiredArgsConstructor
public class HrPerfIndicatorApplicationServiceImpl implements HrPerfIndicatorApplicationService {

    private final HrPerfIndicatorRepository perfIndicatorRepository;
    private final HrPerfPlanRepository perfPlanRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "绩效指标不存在或已删除";
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /** 取数方式白名单（契约 dataSource union 逐字） */
    private static final List<String> DATA_SOURCES = List.of("manual", "system", "okr");

    @Override
    public PageResult<HrPerfIndicator> page(int pageNum, int pageSize, HrPerfIndicatorQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrPerfIndicator condition = new HrPerfIndicator();
        if (query != null) {
            condition.setName(query.getName());
            condition.setDataSource(query.getDataSource());
            condition.setSequence(query.getSequence());
        }
        return perfIndicatorRepository.selectPage(num, size, condition);
    }

    @Override
    public HrPerfIndicator detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrPerfIndicatorCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("绩效指标信息不能为空");
        }
        String name = requireName(cmd.getName());
        requireDataSource(cmd.getDataSource());
        requireNameUnique(name, null);
        validateWeightRange(cmd.getWeightMin(), cmd.getWeightMax());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrPerfIndicator entity = new HrPerfIndicator();
        entity.setName(name);
        entity.setDefinition(cmd.getDefinition() == null ? "" : cmd.getDefinition());
        entity.setDataSource(cmd.getDataSource());
        entity.setWeightMin(cmd.getWeightMin());
        entity.setWeightMax(cmd.getWeightMax());
        entity.setSequence(cmd.getSequence() == null ? "" : cmd.getSequence());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：留痕归调用方成对写/T5 专用端点
        return perfIndicatorRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrPerfIndicatorCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("绩效指标 id 不能为空");
        }
        HrPerfIndicator exist = requireExists(cmd.getId());
        // 先读后改：合并入参与现值后重校字段门（名称唯一排除自身）
        String name = cmd.getName() != null ? requireName(cmd.getName()) : exist.getName();
        String dataSource = cmd.getDataSource() != null ? cmd.getDataSource() : exist.getDataSource();
        BigDecimal min = cmd.getWeightMin() != null ? cmd.getWeightMin() : exist.getWeightMin();
        BigDecimal max = cmd.getWeightMax() != null ? cmd.getWeightMax() : exist.getWeightMax();
        requireDataSource(dataSource);
        requireNameUnique(name, exist.getId());
        validateWeightRange(min, max);
        exist.setName(name);
        exist.setDataSource(dataSource);
        exist.setWeightMin(min);
        exist.setWeightMax(max);
        if (cmd.getDefinition() != null) {
            exist.setDefinition(cmd.getDefinition());
        }
        if (cmd.getSequence() != null) {
            exist.setSequence(cmd.getSequence());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (perfIndicatorRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的绩效指标");
        }
        // 引用禁删先于删（indicator.vue removeIndicator）：被方案引用即整批拒绝（同一事务零写入）
        List<HrPerfPlan> plans = allPlans();
        for (Long id : ids) {
            HrPerfIndicator exist = requireExists(id);
            int refs = 0;
            for (HrPerfPlan plan : plans) {
                if (planReferences(plan, exist.getId())) {
                    refs += 1;
                }
            }
            if (refs > 0) {
                throw new ServiceException("指标「" + exist.getName() + "」被 " + refs + " 个方案引用，禁止删除");
            }
        }
        perfIndicatorRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrPerfIndicator requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("绩效指标 id 不能为空");
        }
        HrPerfIndicator exist = perfIndicatorRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private String requireName(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("指标名称必填");
        }
        return raw.trim();
    }

    private void requireDataSource(String dataSource) {
        if (!DATA_SOURCES.contains(dataSource)) {
            throw new ServiceException("数据来源无效");
        }
    }

    /** 名称唯一门（indicatorFieldsError：重名排除自身；仓储 name 精确过滤） */
    private void requireNameUnique(String name, Long selfId) {
        HrPerfIndicator cond = new HrPerfIndicator();
        cond.setName(name);
        for (HrPerfIndicator it : perfIndicatorRepository.selectPage(1, HrPages.MAX_PAGE_SIZE, cond).getRows()) {
            if (!it.getId().equals(selfId)) {
                throw new ServiceException("指标名称已存在：" + name);
            }
        }
    }

    /** 权重范围门（indicatorFieldsError：0~100 有效数字且上限>0、下限≤上限，null 先拦） */
    private void validateWeightRange(BigDecimal min, BigDecimal max) {
        if (min == null || max == null || min.compareTo(BigDecimal.ZERO) < 0
                || max.compareTo(HUNDRED) > 0 || max.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("权重范围须为 0~100 的有效数字且上限大于 0");
        }
        if (min.compareTo(max) > 0) {
            throw new ServiceException("权重下限不得高于上限");
        }
    }

    /** 全量方案翻页扫描（引用计数用；仓储永远带 del_flag='0'，演示量级方案数） */
    private List<HrPerfPlan> allPlans() {
        List<HrPerfPlan> all = new ArrayList<>();
        int pageNum = 1;
        while (true) {
            PageResult<HrPerfPlan> page = perfPlanRepository.selectPage(pageNum, HrPages.MAX_PAGE_SIZE, null);
            all.addAll(page.getRows());
            if (page.getRows().isEmpty() || (long) pageNum * HrPages.MAX_PAGE_SIZE >= page.getTotal()) {
                return all;
            }
            pageNum += 1;
        }
    }

    /** 方案 items JSON 整块是否引用该指标（refCountOf 同口径） */
    private boolean planReferences(HrPerfPlan plan, Long indicatorId) {
        if (StringUtils.isBlank(plan.getItems()) || !JsonUtils.isJsonArray(plan.getItems())) {
            return false;
        }
        List<HrPerfPlanCmd.PlanItem> items = JsonUtils.parseArray(plan.getItems(), HrPerfPlanCmd.PlanItem.class);
        if (items == null) {
            return false;
        }
        for (HrPerfPlanCmd.PlanItem item : items) {
            if (item != null && indicatorId.equals(item.getIndicatorId())) {
                return true;
            }
        }
        return false;
    }
}
