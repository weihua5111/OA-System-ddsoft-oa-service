package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.payroll.cmd.HrSalaryItemCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryItemQuery;
import org.flowengine.hr.application.payroll.service.HrSalaryItemApplicationService;
import org.flowengine.hr.application.payroll.support.PayrollRules;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryItem;
import org.flowengine.hr.domain.payroll.repository.HrSalaryItemRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryStructureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 薪资项应用服务实现。
 * 20261117-chenweihua：照 B0 通用 CRUD 四件套；模型校验照 salary-structure.vue rowsError（L128-145）——
 * 名称必填且同结构内不重名、kind 白名单 earning/deduction、金额非负有效数字（round2 到分）、
 * 公式点号变量白名单门（structure/formula.ts unknownFormulaVars，TC-PAY-01）。
 * structureId 归属创建后不可迁移（照 B0 userId 防护）；taxable 缺省 true / socialBase 缺省 false（DB DEFAULT）。
 *
 * <p>留痕裁决（B1 红线一致）：通用 CRUD 无副作用——不自动写 changeLog。
 * 被定薪版本引用的薪资项禁删守卫在前端页面层（removedItemBlocked），照 B0 口径服务层不加引用守卫（疑虑见报告）。
 */
@Service("hrSalaryItemApplicationService")
@RequiredArgsConstructor
public class HrSalaryItemApplicationServiceImpl implements HrSalaryItemApplicationService {

    private final HrSalaryItemRepository salaryItemRepository;
    private final HrSalaryStructureRepository salaryStructureRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "薪资项不存在或已删除";

    /**
     * 公式变量白名单（structure/formula.ts L6-15 FORMULA_VARS 逐字：attendance 域与 HrAttendanceMonthly
     * DTO 数值字段对齐，sales.revenue 为销售业绩演示变量）。中文薪资项名与数字系数不是点号变量不进本门。
     */
    private static final List<String> FORMULA_VARS = List.of(
            "attendance.shouldDays",
            "attendance.actualDays",
            "attendance.lateCount",
            "attendance.earlyCount",
            "attendance.absentCount",
            "attendance.leaveHours",
            "attendance.overtimeHours",
            "sales.revenue"
    );
    /** 点号变量形态（structure/formula.ts L17 VAR_RE 逐字） */
    private static final Pattern VAR_RE = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*\\.[A-Za-z_][A-Za-z0-9_]*");

    @Override
    public PageResult<HrSalaryItem> page(int pageNum, int pageSize, HrSalaryItemQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrSalaryItem condition = new HrSalaryItem();
        if (query != null) {
            condition.setStructureId(query.getStructureId());
            condition.setName(query.getName());
            condition.setKind(query.getKind());
            condition.setTaxable(query.getTaxable());
            condition.setSocialBase(query.getSocialBase());
        }
        return salaryItemRepository.selectPage(num, size, condition);
    }

    @Override
    public HrSalaryItem detail(Long id) {
        return requireExists(id);
    }

    @Override
    public List<HrSalaryItem> listByStructureId(Long structureId) {
        return salaryItemRepository.selectByStructureId(structureId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrSalaryItemCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("薪资项信息不能为空");
        }
        if (cmd.getStructureId() == null) {
            throw new ServiceException("请选择薪资结构");
        }
        if (salaryStructureRepository.selectById(cmd.getStructureId()) == null) {
            throw new ServiceException("薪资结构不存在");
        }
        String name = requireName(cmd.getName());
        validateKind(name, cmd.getKind());
        BigDecimal amount = requireAmount(name, cmd.getAmount());
        String formula = cmd.getFormula() == null ? "" : cmd.getFormula();
        validateFormula(formula);
        requireNameUnique(cmd.getStructureId(), name, null);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrSalaryItem entity = new HrSalaryItem();
        entity.setStructureId(cmd.getStructureId());
        entity.setName(name);
        entity.setKind(cmd.getKind());
        entity.setTaxable(cmd.getTaxable() == null ? Boolean.TRUE : cmd.getTaxable());
        entity.setSocialBase(cmd.getSocialBase() == null ? Boolean.FALSE : cmd.getSocialBase());
        entity.setFormula(formula);
        entity.setAmount(amount);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）
        return salaryItemRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrSalaryItemCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("薪资项 id 不能为空");
        }
        HrSalaryItem exist = requireExists(cmd.getId());
        if (cmd.getRevision() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 先读后改：不碰 structureId（行项目归属不可迁移，照 B0 userId 防护）
        String name = cmd.getName() != null ? requireName(cmd.getName()) : exist.getName();
        if (cmd.getName() != null) {
            exist.setName(name);
        }
        if (cmd.getKind() != null) {
            validateKind(name, cmd.getKind());
            exist.setKind(cmd.getKind());
        }
        if (cmd.getAmount() != null) {
            exist.setAmount(requireAmount(name, cmd.getAmount()));
        }
        if (cmd.getFormula() != null) {
            validateFormula(cmd.getFormula());
            exist.setFormula(cmd.getFormula());
        }
        if (cmd.getTaxable() != null) {
            exist.setTaxable(cmd.getTaxable());
        }
        if (cmd.getSocialBase() != null) {
            exist.setSocialBase(cmd.getSocialBase());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        if (cmd.getName() != null) {
            requireNameUnique(exist.getStructureId(), name, exist.getId());
        }
        exist.setRevision(cmd.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (salaryItemRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的薪资项");
        }
        salaryItemRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrSalaryItem requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("薪资项 id 不能为空");
        }
        HrSalaryItem exist = salaryItemRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 名称必填（rowsError「薪资项名称必填」），trim 后落库 */
    private String requireName(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("薪资项名称必填");
        }
        return raw.trim();
    }

    /** kind 白名单（rowsError「薪资项「x」增减类型无效」） */
    private void validateKind(String name, String kind) {
        if (!PayrollRules.KIND_EARNING.equals(kind) && !PayrollRules.KIND_DEDUCTION.equals(kind)) {
            throw new ServiceException("薪资项「" + name + "」增减类型无效");
        }
    }

    /** 金额非负有效数字（rowsError 文案；null 先拦——前端 NaN/null 同拒），round2 到分 */
    private BigDecimal requireAmount(String name, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("薪资项「" + name + "」金额须为非负有效数字");
        }
        return PayrollRules.round2(amount);
    }

    /** 同结构内不重名（rowsError「薪资项名称重复：x」；编辑排除自身） */
    private void requireNameUnique(Long structureId, String name, Long excludeId) {
        for (HrSalaryItem it : salaryItemRepository.selectByStructureId(structureId)) {
            if (name.equals(it.getName()) && !it.getId().equals(excludeId)) {
                throw new ServiceException("薪资项名称重复：" + name);
            }
        }
    }

    /**
     * 公式点号变量白名单门（structure/formula.ts L20-24 unknownFormulaVars 逐字：去重保序，
     * 空数组=通过；调用方据此拒保存并点名未知变量）。
     */
    private void validateFormula(String formula) {
        Matcher m = VAR_RE.matcher(formula == null ? "" : formula);
        Set<String> unknown = new LinkedHashSet<>();
        while (m.find()) {
            if (!FORMULA_VARS.contains(m.group())) {
                unknown.add(m.group());
            }
        }
        if (!unknown.isEmpty()) {
            throw new ServiceException("公式变量不存在：" + String.join("、", unknown)
                    + "（可用：" + String.join("、", FORMULA_VARS) + "）");
        }
    }
}
