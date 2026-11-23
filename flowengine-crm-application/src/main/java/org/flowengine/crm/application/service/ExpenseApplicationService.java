package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.ExpenseCmd;
import org.flowengine.crm.application.cmd.ExpenseReimburseCmd;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.application.support.FinanceUserSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmExpense;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.entity.FeCrmReimbursement;
import org.flowengine.crm.domain.enums.ExpenseStatusEnum;
import org.flowengine.crm.domain.enums.ExpenseTypeEnum;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.query.ExpenseQuery;
import org.flowengine.crm.domain.repository.FeCrmExpenseRepository;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.domain.repository.FeCrmReimbursementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 费用应用服务。
 * 20261026-chenweihua：费用本身不走审批（契约 §4.4 只有通用 CRUD），
 * 审批发生在报销单上；费用侧只提供「挂到哪张报销单」这一个关联动作。
 *
 * <p><b>数据权限口径</b>：费用是 owner 类资源（契约 §2.2），列表默认收敛到当前登录人。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmExpenseApplicationService")
@RequiredArgsConstructor
public class ExpenseApplicationService {

    private final FeCrmExpenseRepository expenseRepository;

    private final FeCrmReimbursementRepository reimbursementRepository;

    /**
     * 订单仓储（BP-11）。
     * 20261030-chenweihua：费用的归属部门取自所属订单（与历史回填口径一致）。
     */
    private final FeCrmOrderRepository orderRepository;

    /**
     * 财务域公共支持（BP-11）。
     * 20261030-chenweihua：数据权限口径收在这里，应用服务与导出取数共用同一份。
     */
    private final CrmFinanceSupport financeSupport;

    private static final int MAX_PAGE_SIZE = 200;

    private static final int DEFAULT_PAGE_SIZE = 10;

    public PageResult<FeCrmExpense> page(int pageNum, int pageSize, ExpenseQuery query) {
        return expenseRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                prepareQuery(query));
    }

    public List<FeCrmExpense> list(ExpenseQuery query) {
        List<FeCrmExpense> rows = expenseRepository.selectList(prepareQuery(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    public FeCrmExpense detail(Long id) {
        return requireExists(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseCmd cmd) {
        validateForCreate(cmd);
        FeCrmExpense expense = new FeCrmExpense();
        expense.setExpenseNo(cmd.getExpenseNo());
        expense.setExpenseName(cmd.getExpenseName());
        expense.setDescription(cmd.getDescription());
        expense.setCustomerId(cmd.getCustomerId());
        expense.setCustomerName(cmd.getCustomerName());
        expense.setOpportunityId(cmd.getOpportunityId());
        expense.setOpportunityName(cmd.getOpportunityName());
        expense.setOrderId(cmd.getOrderId());
        expense.setExpenseType(StringUtils.isNotBlank(cmd.getExpenseType())
                ? cmd.getExpenseType() : ExpenseTypeEnum.OTHER.getCode());
        expense.setAmount(cmd.getAmount());
        expense.setExpenseDate(cmd.getExpenseDate());
        expense.setStatus(ExpenseStatusEnum.UNREIMBURSED.getCode());
        expense.setOwnerId(cmd.getOwnerId() != null ? cmd.getOwnerId() : FinanceUserSupport.currentUserId());
        expense.setOwnerName(StringUtils.isNotBlank(cmd.getOwnerName())
                ? cmd.getOwnerName() : FinanceUserSupport.currentUserName());
        expense.setRemark(cmd.getRemark());
        expense.setDelFlag("0");
        // 20261030-chenweihua（BP-11）：归属部门取所属订单的部门（与历史回填口径一致）
        FeCrmOrder order = cmd.getOrderId() != null ? orderRepository.selectById(cmd.getOrderId()) : null;
        expense.setDeptId(order != null && order.getDeptId() != null
                ? order.getDeptId() : FinanceUserSupport.currentDeptId());
        return expenseRepository.insert(expense);
    }

    /**
     * 修改费用。
     * 20261026-chenweihua：已报销的费用不允许改金额 ——
     * 报销单上的金额是按费用金额汇总出来的，改了费用不改报销单，两边就对不上了。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("费用 id 不能为空");
        }
        FeCrmExpense exist = requireExists(cmd.getId());
        if (ExpenseStatusEnum.REIMBURSED.getCode().equals(exist.getStatus())) {
            throw new ServiceException("已报销的费用不允许修改");
        }
        if (StringUtils.isNotBlank(cmd.getExpenseNo())) {
            exist.setExpenseNo(cmd.getExpenseNo());
        }
        // 费用名称 / 描述允许清空：前端传 '' 表示用户把已填内容删掉了，不能当成「没传」跳过
        if (cmd.getExpenseName() != null) {
            exist.setExpenseName(cmd.getExpenseName());
        }
        if (cmd.getDescription() != null) {
            exist.setDescription(cmd.getDescription());
        }
        if (cmd.getCustomerId() != null) {
            exist.setCustomerId(cmd.getCustomerId());
        }
        if (cmd.getCustomerName() != null) {
            exist.setCustomerName(cmd.getCustomerName());
        }
        if (cmd.getOpportunityId() != null) {
            exist.setOpportunityId(cmd.getOpportunityId());
        }
        if (cmd.getOpportunityName() != null) {
            exist.setOpportunityName(cmd.getOpportunityName());
        }
        if (cmd.getOrderId() != null) {
            exist.setOrderId(cmd.getOrderId());
        }
        if (StringUtils.isNotBlank(cmd.getExpenseType())) {
            exist.setExpenseType(cmd.getExpenseType());
        }
        if (cmd.getAmount() != null) {
            exist.setAmount(cmd.getAmount());
        }
        if (cmd.getExpenseDate() != null) {
            exist.setExpenseDate(cmd.getExpenseDate());
        }
        if (cmd.getOwnerId() != null) {
            exist.setOwnerId(cmd.getOwnerId());
        }
        if (cmd.getOwnerName() != null) {
            exist.setOwnerName(cmd.getOwnerName());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        expenseRepository.update(exist);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmExpense exist = requireExists(id);
        if (ExpenseStatusEnum.REIMBURSED.getCode().equals(exist.getStatus())) {
            throw new ServiceException("已报销的费用不允许删除");
        }
        expenseRepository.deleteById(id);
    }

    /**
     * 把费用关联到报销单。
     * 20261026-chenweihua：关联同时写两个方向 ——
     * 费用侧记 reimbursement_id、报销单侧补 expense_ids，
     * 只写一边会出现「费用认了这张报销单、报销单却没列这笔费用」，报销金额与明细永远对不上。
     */
    @Transactional(rollbackFor = Exception.class)
    public void reimburse(Long id, ExpenseReimburseCmd cmd) {
        if (cmd == null || cmd.getReimbursementId() == null) {
            throw new ServiceException("报销单 id 不能为空");
        }
        FeCrmExpense expense = requireExists(id);
        if (ExpenseStatusEnum.REIMBURSED.getCode().equals(expense.getStatus())) {
            throw new ServiceException("费用已报销，不能重复关联");
        }
        FeCrmReimbursement reimbursement = reimbursementRepository.selectById(cmd.getReimbursementId());
        if (reimbursement == null) {
            throw new ServiceException("报销单不存在或已删除");
        }
        if (!FinanceApprovalStatusEnum.APPROVING.getCode().equals(reimbursement.getStatus())) {
            throw new ServiceException("只能关联审批中的报销单");
        }

        expense.setReimbursementId(reimbursement.getId());
        expense.setStatus(ExpenseStatusEnum.REIMBURSED.getCode());
        expenseRepository.update(expense);

        List<String> expenseIds = reimbursement.getExpenseIds() == null
                ? new ArrayList<>() : new ArrayList<>(reimbursement.getExpenseIds());
        String expenseId = String.valueOf(expense.getId());
        if (!expenseIds.contains(expenseId)) {
            expenseIds.add(expenseId);
            reimbursement.setExpenseIds(expenseIds);
            reimbursementRepository.update(reimbursement);
        }
    }

    /**
     * 存在性 + 数据范围校验：不存在抛业务异常，越权抛 403。
     *
     * <p>20261106-chenweihua（审计 B1，CWE-639）：与回款单/发票同一处缺陷 ——
     * 列表按数据范围收敛，按 id 的单条操作（detail / update / remove / submit）不收敛。
     * 口径与列表同为 {@link CrmScopeGuard}（费用的归属维度是 owner_id）。
     */
    private FeCrmExpense requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("费用 id 不能为空");
        }
        FeCrmExpense exist = expenseRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("费用不存在或已删除");
        }
        CrmScopeGuard.assertScope(exist, "费用",
                FeCrmExpense::getId,
                FeCrmExpense::getOwnerId,
                FeCrmExpense::getDeptId,
                null,
                null);
        return exist;
    }

    /** 新建校验：单号、金额、发生日期必填，金额必须为正 */
    private void validateForCreate(ExpenseCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("费用信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getExpenseNo())) {
            throw new ServiceException("费用单号不能为空");
        }
        if (cmd.getAmount() == null) {
            throw new ServiceException("费用金额不能为空");
        }
        if (cmd.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("费用金额必须大于 0");
        }
        if (cmd.getExpenseDate() == null) {
            throw new ServiceException("费用发生日期不能为空");
        }
        if (StringUtils.isNotBlank(cmd.getExpenseType())
                && ExpenseTypeEnum.ofCode(cmd.getExpenseType()) == null) {
            throw new ServiceException("费用类型取值非法：" + cmd.getExpenseType());
        }
    }

    /**
     * 列表查询前的准备：数据权限收敛。
     *
     * <p>20261030-chenweihua（BP-11）：口径收在 {@link CrmFinanceSupport}，
     * 应用服务与导出取数共用同一份。
     */
    private ExpenseQuery prepareQuery(ExpenseQuery query) {
        return financeSupport.prepareExpenseQuery(query);
    }

    private int normalizePageSize(int pageSize) {
        if (pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }
}
