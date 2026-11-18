package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.payroll.cmd.HrTaxDeductionCmd;
import org.flowengine.hr.application.payroll.query.HrTaxDeductionQuery;
import org.flowengine.hr.application.payroll.service.HrTaxDeductionApplicationService;
import org.flowengine.hr.application.payroll.support.PayrollRules;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.payroll.entity.HrTaxDeduction;
import org.flowengine.hr.domain.payroll.repository.HrTaxDeductionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 个税专项附加扣除应用服务实现。
 * 20261117-chenweihua：模型校验照 tax-deduction.vue resolveDraft（L136-154）——仅在职可申报、
 * kind 7 类中文枚举白名单（契约冻结逐字）、月度扣除额 >0 有效数字（round2 后判正，照 B1-T6 Nit-B
 * 先例防亚分位 0.00 落库）、年度 1970~2100、同员工同类同年唯一（编辑排除自身）。
 * 编辑变更申报口径（kind/monthlyAmount/year 任一变化）reviewed 重置 false 待重审（核算只消费 reviewed
 * 记录，改额不重审会静默放行变更金额）；仅改 reviewed（toggleReviewed 审核路径，口径未变）不触发重置。
 * userId 创建后不可迁移（编辑态员工归属固定）。
 *
 * <p>留痕裁决（B1 红线一致）：通用 CRUD 无副作用——不自动写 changeLog，申报/审核留痕归调用方成对写。
 * 扣除金额为政策定额非薪资派生，展示与留痕均明文，不适用 SALARY_VIEW 掩码口径（页面头注 T5 C1 裁决）。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrTaxDeductionApplicationService")
@RequiredArgsConstructor
public class HrTaxDeductionApplicationServiceImpl implements HrTaxDeductionApplicationService {

    private final HrTaxDeductionRepository taxDeductionRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "专项附加扣除不存在或已删除";
    private static final String DUPLICATE_MSG = "该员工该年度已有同类申报";
    private static final String STATUS_REGULAR = "regular";
    private static final String STATUS_PROBATION = "probation";

    /** kind 7 类中文枚举白名单（types/api/hr/payroll.ts L65 契约冻结逐字，不得增删改名） */
    private static final List<String> KINDS = List.of(
            "子女教育", "继续教育", "大病医疗", "住房贷款利息", "住房租金", "赡养老人", "3岁以下婴幼儿照护"
    );

    @Override
    public PageResult<HrTaxDeduction> page(int pageNum, int pageSize, HrTaxDeductionQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrTaxDeduction condition = new HrTaxDeduction();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setKind(query.getKind());
            condition.setYear(query.getYear());
            condition.setReviewed(query.getReviewed());
        }
        return taxDeductionRepository.selectPage(num, size, condition);
    }

    @Override
    public HrTaxDeduction detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrTaxDeductionCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("专项附加扣除信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        requireActiveEmployee(cmd.getUserId());
        validateKind(cmd.getKind());
        BigDecimal amount = requireAmount(cmd.getMonthlyAmount());
        int year = requireYear(cmd.getYear());
        requireKindYearUnique(cmd.getUserId(), cmd.getKind(), year, null);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrTaxDeduction entity = new HrTaxDeduction();
        entity.setUserId(cmd.getUserId());
        entity.setKind(cmd.getKind());
        entity.setMonthlyAmount(amount);
        entity.setYear(year);
        // 新增天然未审核（resolveDraft payload reviewed:false；cmd 携带值不消费）
        entity.setReviewed(Boolean.FALSE);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：申报登记留痕归调用方成对写
        return taxDeductionRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrTaxDeductionCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("专项附加扣除 id 不能为空");
        }
        HrTaxDeduction exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId（员工归属编辑态固定不可改，照 B0 防护）
        String kind = exist.getKind();
        BigDecimal amount = exist.getMonthlyAmount();
        Integer year = exist.getYear();
        boolean caliberChanged = false;
        if (cmd.getKind() != null) {
            validateKind(cmd.getKind());
            caliberChanged |= !cmd.getKind().equals(kind);
            kind = cmd.getKind();
        }
        if (cmd.getMonthlyAmount() != null) {
            BigDecimal validated = requireAmount(cmd.getMonthlyAmount());
            caliberChanged |= amount == null || validated.compareTo(amount) != 0;
            amount = validated;
        }
        if (cmd.getYear() != null) {
            int validated = requireYear(cmd.getYear());
            caliberChanged |= year == null || validated != year;
            year = validated;
        }
        requireKindYearUnique(exist.getUserId(), kind, year, exist.getId());
        exist.setKind(kind);
        exist.setMonthlyAmount(amount);
        exist.setYear(year);
        if (caliberChanged) {
            // 编辑变更申报口径重置待重审（resolveDraft reviewed:false；核算只消费已审核记录）
            exist.setReviewed(Boolean.FALSE);
        } else if (cmd.getReviewed() != null) {
            // 审核 toggle 路径（toggleReviewed：口径未变仅翻转 reviewed），不触发重置
            exist.setReviewed(cmd.getReviewed());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (taxDeductionRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：申报编辑/审核留痕归调用方成对写
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的专项附加扣除");
        }
        taxDeductionRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrTaxDeduction requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("专项附加扣除 id 不能为空");
        }
        HrTaxDeduction exist = taxDeductionRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 仅在职员工可申报（resolveDraft「仅在职员工可申报」；离职者扣除随离职结算不再新增） */
    private void requireActiveEmployee(Long userId) {
        HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(userId);
        if (emp == null || (!STATUS_REGULAR.equals(emp.getEmpStatus()) && !STATUS_PROBATION.equals(emp.getEmpStatus()))) {
            throw new ServiceException("仅在职员工可申报");
        }
    }

    /** kind 白名单（「扣除类别不合法」逐字文案） */
    private void validateKind(String kind) {
        if (!KINDS.contains(kind)) {
            throw new ServiceException("扣除类别不合法");
        }
    }

    /** 月度扣除额 >0（round2 后判正：0.001 亚分位舍入为 0.00 必须拒绝，照 B1-T6 Nit-B 先例） */
    private BigDecimal requireAmount(BigDecimal raw) {
        if (raw == null) {
            throw new ServiceException("月度扣除额须为大于 0 的有效数字");
        }
        BigDecimal amount = PayrollRules.round2(raw);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("月度扣除额须为大于 0 的有效数字");
        }
        return amount;
    }

    /** 年度有效年份（1970~2100，「年度须为有效年份」逐字文案） */
    private int requireYear(Integer raw) {
        if (raw == null || raw < 1970 || raw > 2100) {
            throw new ServiceException("年度须为有效年份");
        }
        return raw;
    }

    /** 同员工同类同年唯一（编辑排除自身；仓储 selectByUserId 一人多类别多条，内存比对 kind+year） */
    private void requireKindYearUnique(Long userId, String kind, Integer year, Long excludeId) {
        boolean dup = taxDeductionRepository.selectByUserId(userId).stream()
                .anyMatch(d -> Objects.equals(kind, d.getKind()) && Objects.equals(year, d.getYear())
                        && !d.getId().equals(excludeId));
        if (dup) {
            throw new ServiceException(DUPLICATE_MSG);
        }
    }
}
