package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.CrmApprovalFlowCmd;
import org.flowengine.crm.application.cmd.CrmDocDetailCmd;
import org.flowengine.crm.application.cmd.FinanceApproveCmd;
import org.flowengine.crm.application.cmd.ReimbursementCmd;
import org.flowengine.crm.application.support.CrmApprovalActorGuard;
import org.flowengine.crm.application.support.CrmApproverResolver;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.application.support.FinanceUserSupport;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmExpense;
import org.flowengine.crm.domain.entity.FeCrmReimbursement;
import org.flowengine.crm.domain.enums.CrmDocDomainEnum;
import org.flowengine.crm.domain.enums.CrmFlowActionEnum;
import org.flowengine.crm.domain.enums.ExpenseStatusEnum;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.query.ReimbursementQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.domain.repository.FeCrmExpenseRepository;
import org.flowengine.crm.domain.repository.FeCrmReimbursementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 报销单应用服务。
 * 20261026-chenweihua：报销审批通过时把关联费用一并置为已报销并回填 reimbursement_id ——
 * 费用与报销单是「谁报销了谁」的双向关系，只改报销单状态会出现
 * 「报销单已通过、费用还挂在未报销列表里」，财务核销时两边对不上。
 *
 * <p><b>数据权限口径</b>：报销单按申请人维度组织（契约 §2.2 未列入 owner 类），
 * 列表不做「只看自己」收敛，由查询条件里的 applicantId 决定范围。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmReimbursementApplicationService")
@RequiredArgsConstructor
public class ReimbursementApplicationService {

    private final FeCrmReimbursementRepository reimbursementRepository;

    private final FeCrmExpenseRepository expenseRepository;

    private final FeCrmApprovalRepository approvalRepository;

    /**
     * 财务域公共支持（BP-11）。
     * 20261030-chenweihua：数据权限口径收在这里，应用服务与导出取数共用同一份。
     */
    private final CrmFinanceSupport financeSupport;

    /**
     * 20261104-chenweihua（BP-04）：审批动作流水。
     * 报销单详情页的动态区此前只有前端硬拼的两条（已提交 / 审批结果），现在由这里写的轨迹渲染。
     */
    private final CrmApprovalFlowApplicationService approvalFlowApplicationService;

    /** 20261104-chenweihua（BP-04）：统一单据详情（状态 + 可执行动作 + 审批轨迹） */
    private final CrmDocDetailApplicationService docDetailApplicationService;

    /** 20261104-chenweihua（BP-04）：审批人指派（部门负责人 = 一级审批人） */
    private final CrmApproverResolver approverResolver;

    /** 20261104-chenweihua（BP-04）：审批越权守卫（已指派 ⇒ 必须是指派人） */
    private final CrmApprovalActorGuard approvalActorGuard;

    /** 审批单的业务类型：报销 */
    private static final String BIZ_TYPE_REIMBURSEMENT = "reimbursement";

    private static final int MAX_PAGE_SIZE = 200;

    private static final int DEFAULT_PAGE_SIZE = 10;

    public PageResult<FeCrmReimbursement> page(int pageNum, int pageSize, ReimbursementQuery query) {
        return reimbursementRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                prepareQuery(query));
    }

    public List<FeCrmReimbursement> list(ReimbursementQuery query) {
        List<FeCrmReimbursement> rows = reimbursementRepository.selectList(prepareQuery(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    public FeCrmReimbursement detail(Long id) {
        return requireExists(id);
    }

    /**
     * 单据详情（BP-04）：单据主体 + 当前状态 + 可执行动作 + 审批轨迹。
     *
     * <p>20261104-chenweihua（BP-04）：原先页面要自己调「报销单 + 审批单 + 轨迹」三四个接口，
     * 再在前端拼「现在能做什么」；这里一次给全，状态与动作的判定口径与服务端一致。
     *
     * @param id 报销单 id
     * @return 详情
     */
    public CrmDocDetailVO docDetail(Long id) {
        FeCrmReimbursement reimbursement = requireExists(id);
        CrmDocDetailCmd cmd = new CrmDocDetailCmd();
        cmd.setDomain(CrmDocDomainEnum.REIMBURSEMENT);
        cmd.setDocId(reimbursement.getId());
        cmd.setStatus(reimbursement.getStatus());
        cmd.setDoc(reimbursement);
        // 报销单没有 owner_id，归属人就是申请人（本人动作按申请人判定）
        cmd.setOwnerId(reimbursement.getApplicantId());
        cmd.setApprovalId(reimbursement.getApprovalId());
        return docDetailApplicationService.build(cmd);
    }

    /**
     * 列表查询前的准备：数据权限收敛。
     *
     * <p>20261030-chenweihua（BP-11）：口径收在 {@link CrmFinanceSupport}，
     * 应用服务与导出取数共用同一份。
     */
    private ReimbursementQuery prepareQuery(ReimbursementQuery query) {
        return financeSupport.prepareReimbursementQuery(query);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReimbursementCmd cmd) {
        validateForCreate(cmd);
        FeCrmReimbursement reimbursement = new FeCrmReimbursement();
        reimbursement.setReimbursementNo(cmd.getReimbursementNo());
        reimbursement.setApplicantId(cmd.getApplicantId() != null
                ? cmd.getApplicantId() : FinanceUserSupport.currentUserId());
        reimbursement.setApplicantName(StringUtils.isNotBlank(cmd.getApplicantName())
                ? cmd.getApplicantName() : FinanceUserSupport.currentUserName());
        reimbursement.setDeptId(cmd.getDeptId() != null ? cmd.getDeptId() : FinanceUserSupport.currentDeptId());
        reimbursement.setAmount(cmd.getAmount());
        reimbursement.setStatus(FinanceApprovalStatusEnum.UNSUBMITTED.getCode());
        reimbursement.setApplyTime(cmd.getApplyTime() != null ? cmd.getApplyTime() : LocalDateTime.now());
        reimbursement.setExpenseIds(cmd.getExpenseIds() == null ? new ArrayList<>() : cmd.getExpenseIds());
        reimbursement.setRemark(cmd.getRemark());
        reimbursement.setDelFlag("0");
        return reimbursementRepository.insert(reimbursement);
    }

    /**
     * 修改报销单。
     * 20261026-chenweihua：审批中的报销单允许改明细与金额；
     * 审批结果与审批时间不采信前端传值，只能由审批动作产生。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ReimbursementCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("报销单 id 不能为空");
        }
        FeCrmReimbursement exist = requireExists(cmd.getId());
        FinanceApprovalStatusEnum docStatus = FinanceApprovalStatusEnum.ofCode(exist.getStatus());
        if (docStatus == null || !docStatus.isEditable()) {
            throw new ServiceException("报销单当前状态「"
                    + (docStatus == null ? exist.getStatus() : docStatus.getLabel()) + "」不允许修改");
        }
        if (StringUtils.isNotBlank(cmd.getReimbursementNo())) {
            exist.setReimbursementNo(cmd.getReimbursementNo());
        }
        if (cmd.getApplicantId() != null) {
            exist.setApplicantId(cmd.getApplicantId());
        }
        if (cmd.getApplicantName() != null) {
            exist.setApplicantName(cmd.getApplicantName());
        }
        if (cmd.getDeptId() != null) {
            exist.setDeptId(cmd.getDeptId());
        }
        if (cmd.getAmount() != null) {
            exist.setAmount(cmd.getAmount());
        }
        if (cmd.getExpenseIds() != null) {
            exist.setExpenseIds(cmd.getExpenseIds());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        reimbursementRepository.update(exist);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmReimbursement exist = requireExists(id);
        FinanceApprovalStatusEnum docStatus = FinanceApprovalStatusEnum.ofCode(exist.getStatus());
        if (docStatus == null || !docStatus.isEditable()) {
            throw new ServiceException("报销单当前状态「"
                    + (docStatus == null ? exist.getStatus() : docStatus.getLabel()) + "」不允许删除");
        }
        reimbursementRepository.deleteById(id);
    }

    /** 提交审批：审批单与报销单同事务写入，避免孤儿审批 */
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        FeCrmReimbursement reimbursement = requireExists(id);
        FinanceApprovalStatusEnum docStatus = FinanceApprovalStatusEnum.ofCode(reimbursement.getStatus());
        if (docStatus == null || !docStatus.isSubmittable()) {
            throw new ServiceException("报销单当前状态「"
                    + (docStatus == null ? reimbursement.getStatus() : docStatus.getLabel()) + "」不允许提交审批");
        }
        FeCrmApproval approval = new FeCrmApproval();
        approval.setSerialNo(reimbursement.getReimbursementNo());
        approval.setBizType(BIZ_TYPE_REIMBURSEMENT);
        approval.setBizId(reimbursement.getId());
        approval.setBizName(reimbursement.getApplicantName());
        approval.setBizAmount(reimbursement.getAmount());
        approval.setApplicantId(reimbursement.getApplicantId());
        approval.setApplicantName(reimbursement.getApplicantName());
        approval.setDeptId(reimbursement.getDeptId());
        approval.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        approval.setApplyTime(LocalDateTime.now());
        // 20261104-chenweihua（BP-04）：指派一级审批人（申请人所在部门负责人）。
        // 此前这一步整个缺位 —— 审批单不写 current_approver_id，
        // 于是「谁能审批」只看权限码，任何持 crm:reimbursement:approve 的人都能批任意报销单。
        assignApprover(approval, reimbursement.getApplicantId(), reimbursement.getDeptId());
        Long approvalId = approvalRepository.insert(approval);

        reimbursement.setApprovalId(approvalId);
        reimbursement.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        reimbursementRepository.update(reimbursement);

        // 20261104-chenweihua（BP-04）：写审批轨迹（报销单动态区的第一条）
        // fromStatus 取提交前的真实状态：草稿是 unsubmitted，被否决/被驳回/被撤销后重提是 rejected/returned/revoked
        recordFlow(reimbursement.getId(), approvalId, CrmFlowActionEnum.SUBMIT.getCode(),
                docStatus.getCode(), FinanceApprovalStatusEnum.APPROVING.getCode(), null);
    }

    /**
     * 审批。
     * 20261026-chenweihua：审批通过时把关联费用批量置为已报销并回填 reimbursement_id，
     * 批量更新走 updateBatch —— 逐条 update 会把一次审批放大成 N 次数据库往返。
     */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, FinanceApproveCmd cmd) {
        FinanceApprovalStatusEnum target = parseResult(cmd);
        FeCrmReimbursement reimbursement = requireExists(id);
        if (!FinanceApprovalStatusEnum.APPROVING.getCode().equals(reimbursement.getStatus())) {
            throw new ServiceException("报销单不处于审批中状态，不能审批");
        }
        // 20261104-chenweihua（BP-04）：审批人身份校验收敛到共享守卫。
        // 财务域此前压根没有这一步，而提交时也不写 currentApproverId ——
        // 「谁能审批」100% 只看权限码，任何持 crm:reimbursement:approve 的人都能批任意报销单。
        FeCrmApproval approval = findApproval(reimbursement.getApprovalId());
        approvalActorGuard.assertCanApprove(approval, FinanceUserSupport.currentUserId(), "报销单");
        reimbursement.setStatus(target.getCode());
        if (target == FinanceApprovalStatusEnum.APPROVED) {
            reimbursement.setApproveTime(LocalDateTime.now());
        }
        reimbursementRepository.update(reimbursement);

        syncApproval(reimbursement.getApprovalId(), target.getCode(), cmd.getRemark());
        if (target == FinanceApprovalStatusEnum.APPROVED) {
            markExpensesReimbursed(reimbursement);
        }

        // 20261104-chenweihua（BP-04）：写审批轨迹（报销单动态区）
        recordFlow(reimbursement.getId(), reimbursement.getApprovalId(), toFlowAction(target),
                FinanceApprovalStatusEnum.APPROVING.getCode(), target.getCode(), cmd.getRemark());
    }

    /**
     * 关联费用置为已报销。
     * 20261026-chenweihua：expense_ids 存的是字符串形式的 id（契约 §2.1），
     * 解析不了的条目跳过而不是让整次审批失败 —— 一条脏数据不该卡住整张报销单。
     */
    private void markExpensesReimbursed(FeCrmReimbursement reimbursement) {
        List<String> expenseIds = reimbursement.getExpenseIds();
        if (expenseIds == null || expenseIds.isEmpty()) {
            return;
        }
        List<Long> ids = new ArrayList<>();
        for (String expenseId : expenseIds) {
            if (StringUtils.isBlank(expenseId)) {
                continue;
            }
            try {
                ids.add(Long.valueOf(expenseId.trim()));
            } catch (NumberFormatException e) {
                log.warn("报销单 {} 的关联费用 id 非法：{}", reimbursement.getReimbursementNo(), expenseId);
            }
        }
        if (ids.isEmpty()) {
            return;
        }
        List<FeCrmExpense> expenses = expenseRepository.selectByIds(ids);
        if (expenses.isEmpty()) {
            return;
        }
        for (FeCrmExpense expense : expenses) {
            expense.setStatus(ExpenseStatusEnum.REIMBURSED.getCode());
            expense.setReimbursementId(reimbursement.getId());
        }
        expenseRepository.updateBatch(expenses);
    }

    /** 同步审批单状态 */
    private void syncApproval(Long approvalId, String status, String remark) {
        if (approvalId == null) {
            return;
        }
        FeCrmApproval approval = approvalRepository.selectById(approvalId);
        if (approval == null) {
            log.warn("审批单 {} 不存在，无法同步状态", approvalId);
            return;
        }
        approval.setStatus(status);
        approval.setApproveTime(LocalDateTime.now());
        approval.setApproveRemark(remark);
        approvalRepository.update(approval);
    }

    /** 解析审批结果：契约取值 approved/rejected/returned，同时兼容动词写法 approve/reject/return/revoke */
    private FinanceApprovalStatusEnum parseResult(FinanceApproveCmd cmd) {
        if (cmd == null || StringUtils.isBlank(cmd.getResult())) {
            throw new ServiceException("审批结果不能为空");
        }
        String result = cmd.getResult().trim();
        FinanceApprovalStatusEnum target = FinanceApprovalStatusEnum.ofCode(result);
        if (target != null) {
            return target;
        }
        switch (result) {
            case "approve" -> {
                return FinanceApprovalStatusEnum.APPROVED;
            }
            case "reject" -> {
                return FinanceApprovalStatusEnum.REJECTED;
            }
            case "return" -> {
                return FinanceApprovalStatusEnum.RETURNED;
            }
            case "revoke" -> {
                return FinanceApprovalStatusEnum.REVOKED;
            }
            default -> throw new ServiceException("审批结果取值非法：" + result);
        }
    }

    /**
     * 指派一级审批人（BP-04）。
     *
     * <p>20261104-chenweihua（BP-04）：按「申请人所在部门负责人」指派。
     * 宿主 {@code sys_dept.leader} 就是这个来源，没有就不指派（退回旧口径并告警）。
     */
    private void assignApprover(FeCrmApproval approval, Long applicantId, Long deptId) {
        Long approverId = approverResolver.resolveApproverId(applicantId, deptId);
        if (approverId == null) {
            return;
        }
        approval.setCurrentApproverId(approverId);
        approval.setCurrentApproverName(approverResolver.resolveApproverName(approverId));
    }

    /**
     * 写一条审批轨迹（BP-04）。
     *
     * <p>20261104-chenweihua（BP-04）：写轨迹失败不阻断主流程 ——
     * 审批已经发生的事，不能因为记账失败被回滚。
     */
    private void recordFlow(Long docId, Long approvalId, String action, String fromStatus, String toStatus, String remark) {
        CrmApprovalFlowCmd cmd = new CrmApprovalFlowCmd();
        cmd.setApprovalId(approvalId);
        cmd.setBizType(CrmDocDomainEnum.REIMBURSEMENT.getCode());
        cmd.setBizId(docId);
        cmd.setAction(action);
        cmd.setFromStatus(fromStatus);
        cmd.setToStatus(toStatus);
        cmd.setRemark(remark);
        approvalFlowApplicationService.record(cmd);
    }

    /**
     * 审批结果 → 轨迹动作。
     *
     * <p>20261104-chenweihua（BP-04）：审批结果编码（approved / rejected / returned）
     * 与轨迹动作编码（approve / reject / return）不是同一套词 ——
     * 前者说「结果落在哪个状态」，后者说「发生了什么动作」。
     *
     * <p>动作按 {@code parseResult} 归一化后的枚举判定：前端按钮习惯用动词写法
     * （approve / reject / return / revoke），归一化后才是同一套状态码。
     */
    private String toFlowAction(FinanceApprovalStatusEnum target) {
        if (target == FinanceApprovalStatusEnum.APPROVED) {
            return CrmFlowActionEnum.APPROVE.getCode();
        }
        if (target == FinanceApprovalStatusEnum.REJECTED) {
            return CrmFlowActionEnum.REJECT.getCode();
        }
        if (target == FinanceApprovalStatusEnum.RETURNED) {
            return CrmFlowActionEnum.RETURN.getCode();
        }
        return CrmFlowActionEnum.REVOKE.getCode();
    }

    /** 查审批单；没有 id 或单据不存在时返回 null */
    private FeCrmApproval findApproval(Long approvalId) {
        if (approvalId == null) {
            return null;
        }
        return approvalRepository.selectById(approvalId);
    }

    /** 存在性校验：不存在抛业务异常 */
    private FeCrmReimbursement requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("报销单 id 不能为空");
        }
        FeCrmReimbursement exist = reimbursementRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("报销单不存在或已删除");
        }
        // 20261106-chenweihua（审计 B1，CWE-639）：归属位用 applicantId（申请人），
        // 与 CrmFinanceSupport.prepareReimbursementQuery 的读取口径同一列 ——
        // 换成 owner_id 就会「列表点得进、详情 403」（报销表里没有 owner_id）。
        CrmScopeGuard.assertScope(exist, "报销单",
                FeCrmReimbursement::getId,
                FeCrmReimbursement::getApplicantId,
                FeCrmReimbursement::getDeptId,
                null,
                null);
        return exist;
    }

    /** 新建校验：单号、申请人、金额必填，金额必须为正 */
    private void validateForCreate(ReimbursementCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("报销单信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getReimbursementNo())) {
            throw new ServiceException("报销单号不能为空");
        }
        if (cmd.getApplicantId() == null && FinanceUserSupport.currentUserId() == null) {
            throw new ServiceException("申请人不能为空");
        }
        if (cmd.getAmount() == null) {
            throw new ServiceException("报销金额不能为空");
        }
        if (cmd.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("报销金额必须大于 0");
        }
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
