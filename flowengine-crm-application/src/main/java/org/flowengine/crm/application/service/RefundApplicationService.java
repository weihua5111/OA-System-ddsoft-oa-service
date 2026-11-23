package org.flowengine.crm.application.service;

import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.CrmApprovalFlowCmd;
import org.flowengine.crm.application.cmd.CrmDocDetailCmd;
import org.flowengine.crm.application.cmd.FinanceApproveCmd;
import org.flowengine.crm.application.cmd.RefundCmd;
import org.flowengine.crm.application.support.CrmApprovalActorGuard;
import org.flowengine.crm.application.support.CrmApproverResolver;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.application.support.FinanceUserSupport;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.entity.FeCrmRefund;
import org.flowengine.crm.domain.enums.CrmDocDomainEnum;
import org.flowengine.crm.domain.enums.CrmFlowActionEnum;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.query.RefundQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.domain.repository.FeCrmRefundRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 退款单应用服务。
 * 20261026-chenweihua：与回款单同构，只是审批单 biz_type 不同（refund），
 * 差别在于退款不冲减回款计划 —— 计划记的是「应收」，
 * 退款冲减的是订单实收额，两者是不同的账，两边都改会让应收与实收互相抵消。
 *
 * <p><b>数据权限口径</b>：退款单是 owner 类资源（契约 §2.2），列表默认收敛到当前登录人。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmRefundApplicationService")
@RequiredArgsConstructor
public class RefundApplicationService {

    private final FeCrmRefundRepository refundRepository;

    private final FeCrmApprovalRepository approvalRepository;

    /**
     * 订单仓储（BP-11）。
     * 20261030-chenweihua：退款的归属部门取自所属订单（与历史回填口径一致）。
     */
    private final FeCrmOrderRepository orderRepository;

    /**
     * 财务域公共支持（BP-11）。
     * 20261030-chenweihua：数据权限口径收在这里，应用服务与导出取数共用同一份。
     */
    private final CrmFinanceSupport financeSupport;

    /**
     * 20261104-chenweihua（BP-04）：审批动作流水。
     * 退款单详情页的动态区此前只有前端硬拼的两条（已提交 / 审批结果），现在由这里写的轨迹渲染。
     */
    private final CrmApprovalFlowApplicationService approvalFlowApplicationService;

    /** 20261104-chenweihua（BP-04）：统一单据详情（状态 + 可执行动作 + 审批轨迹） */
    private final CrmDocDetailApplicationService docDetailApplicationService;

    /** 20261104-chenweihua（BP-04）：审批人指派（部门负责人 = 一级审批人） */
    private final CrmApproverResolver approverResolver;

    /** 20261104-chenweihua（BP-04）：审批越权守卫（已指派 ⇒ 必须是指派人） */
    private final CrmApprovalActorGuard approvalActorGuard;

    /** 审批单的业务类型：退款 */
    private static final String BIZ_TYPE_REFUND = "refund";

    private static final int MAX_PAGE_SIZE = 200;

    private static final int DEFAULT_PAGE_SIZE = 10;

    public PageResult<FeCrmRefund> page(int pageNum, int pageSize, RefundQuery query) {
        return refundRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                prepareQuery(query));
    }

    public List<FeCrmRefund> list(RefundQuery query) {
        List<FeCrmRefund> rows = refundRepository.selectList(prepareQuery(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    public FeCrmRefund detail(Long id) {
        return requireExists(id);
    }

    /**
     * 单据详情（BP-04）：单据主体 + 当前状态 + 可执行动作 + 审批轨迹。
     *
     * <p>20261104-chenweihua（BP-04）：原先页面要自己调「退款单 + 审批单 + 轨迹」三四个接口，
     * 再在前端拼「现在能做什么」；这里一次给全，状态与动作的判定口径与服务端一致。
     *
     * @param id 退款单 id
     * @return 详情
     */
    public CrmDocDetailVO docDetail(Long id) {
        FeCrmRefund refund = requireExists(id);
        CrmDocDetailCmd cmd = new CrmDocDetailCmd();
        cmd.setDomain(CrmDocDomainEnum.REFUND);
        cmd.setDocId(refund.getId());
        cmd.setStatus(refund.getStatus());
        cmd.setDoc(refund);
        cmd.setOwnerId(refund.getOwnerId());
        cmd.setApprovalId(refund.getApprovalId());
        return docDetailApplicationService.build(cmd);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(RefundCmd cmd) {
        validateForCreate(cmd);
        FeCrmRefund refund = new FeCrmRefund();
        refund.setRefundNo(cmd.getRefundNo());
        refund.setCustomerId(cmd.getCustomerId());
        refund.setCustomerName(cmd.getCustomerName());
        refund.setOrderId(cmd.getOrderId());
        refund.setOrderNo(cmd.getOrderNo());
        refund.setAmount(cmd.getAmount());
        refund.setRefundDate(cmd.getRefundDate());
        refund.setReason(cmd.getReason());
        refund.setStatus(FinanceApprovalStatusEnum.UNSUBMITTED.getCode());
        refund.setOwnerId(cmd.getOwnerId() != null ? cmd.getOwnerId() : FinanceUserSupport.currentUserId());
        refund.setOwnerName(StringUtils.isNotBlank(cmd.getOwnerName())
                ? cmd.getOwnerName() : FinanceUserSupport.currentUserName());
        refund.setRemark(cmd.getRemark());
        refund.setMethod(cmd.getMethod());
        refund.setContactName(cmd.getContactName());
        refund.setDescription(cmd.getDescription());
        refund.setDelFlag("0");
        // 20261030-chenweihua（BP-11）：归属部门取所属订单的部门（与历史回填口径一致）
        FeCrmOrder order = cmd.getOrderId() != null ? orderRepository.selectById(cmd.getOrderId()) : null;
        refund.setDeptId(order != null && order.getDeptId() != null
                ? order.getDeptId() : FinanceUserSupport.currentDeptId());
        return refundRepository.insert(refund);
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(RefundCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("退款单 id 不能为空");
        }
        FeCrmRefund exist = requireExists(cmd.getId());
        FinanceApprovalStatusEnum docStatus = FinanceApprovalStatusEnum.ofCode(exist.getStatus());
        if (docStatus == null || !docStatus.isEditable()) {
            throw new ServiceException("退款单当前状态「"
                    + (docStatus == null ? exist.getStatus() : docStatus.getLabel()) + "」不允许修改");
        }
        if (StringUtils.isNotBlank(cmd.getRefundNo())) {
            exist.setRefundNo(cmd.getRefundNo());
        }
        if (cmd.getCustomerId() != null) {
            exist.setCustomerId(cmd.getCustomerId());
        }
        if (cmd.getCustomerName() != null) {
            exist.setCustomerName(cmd.getCustomerName());
        }
        if (cmd.getOrderId() != null) {
            exist.setOrderId(cmd.getOrderId());
        }
        if (cmd.getOrderNo() != null) {
            exist.setOrderNo(cmd.getOrderNo());
        }
        if (cmd.getAmount() != null) {
            exist.setAmount(cmd.getAmount());
        }
        if (cmd.getRefundDate() != null) {
            exist.setRefundDate(cmd.getRefundDate());
        }
        if (cmd.getReason() != null) {
            exist.setReason(cmd.getReason());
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
        // 20261123-chenweihua：退款方式 / 联系人 / 退款描述是列表里的三列，Cmd 补齐后允许清空
        if (cmd.getMethod() != null) {
            exist.setMethod(cmd.getMethod());
        }
        if (cmd.getContactName() != null) {
            exist.setContactName(cmd.getContactName());
        }
        if (cmd.getDescription() != null) {
            exist.setDescription(cmd.getDescription());
        }
        refundRepository.update(exist);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmRefund exist = requireExists(id);
        FinanceApprovalStatusEnum docStatus = FinanceApprovalStatusEnum.ofCode(exist.getStatus());
        if (docStatus == null || !docStatus.isEditable()) {
            throw new ServiceException("退款单当前状态「"
                    + (docStatus == null ? exist.getStatus() : docStatus.getLabel()) + "」不允许删除");
        }
        refundRepository.deleteById(id);
    }

    /** 提交审批：审批单与退款单同事务写入，避免出现孤儿审批 */
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        FeCrmRefund refund = requireExists(id);
        FinanceApprovalStatusEnum docStatus = FinanceApprovalStatusEnum.ofCode(refund.getStatus());
        if (docStatus == null || !docStatus.isSubmittable()) {
            throw new ServiceException("退款单当前状态「"
                    + (docStatus == null ? refund.getStatus() : docStatus.getLabel()) + "」不允许提交审批");
        }
        FeCrmApproval approval = new FeCrmApproval();
        approval.setSerialNo(refund.getRefundNo());
        approval.setBizType(BIZ_TYPE_REFUND);
        approval.setBizId(refund.getId());
        approval.setBizName(refund.getCustomerName());
        approval.setBizAmount(refund.getAmount());
        // 20261103-chenweihua（BP-03）：写表单快照 ——
        // 审批列表《退款审批》页的「关联订单 / 退款方式 / 退款日期」三列取自快照，
        // 此前这里什么都不写，那三列在页面上永远是「—」。
        approval.setFormData(buildRefundFormData(refund));
        approval.setApplicantId(FinanceUserSupport.currentUserId());
        approval.setApplicantName(FinanceUserSupport.currentUserName());
        approval.setDeptId(FinanceUserSupport.currentDeptId());
        approval.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        approval.setApplyTime(LocalDateTime.now());
        // 20261104-chenweihua（BP-04）：指派一级审批人（申请人所在部门负责人）。
        // 此前这一步整个缺位 —— 审批单不写 current_approver_id，
        // 于是「谁能审批」只看权限码，任何持 crm:refund:approve 的人都能批任意退款单。
        assignApprover(approval, FinanceUserSupport.currentUserId(), refund.getDeptId());
        Long approvalId = approvalRepository.insert(approval);

        refund.setApprovalId(approvalId);
        refund.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        // 20261030-chenweihua（BP-11）：提交时间 = 单据提交进入审批的时刻（不回填历史单据）
        refund.setApplyTime(LocalDateTime.now());
        refundRepository.update(refund);

        // 20261104-chenweihua（BP-04）：写审批轨迹（退款单动态区的第一条）
        // fromStatus 取提交前的真实状态：草稿是 unsubmitted，被否决/被驳回/被撤销后重提是 rejected/returned/revoked
        recordFlow(refund.getId(), approvalId, CrmFlowActionEnum.SUBMIT.getCode(),
                docStatus.getCode(), FinanceApprovalStatusEnum.APPROVING.getCode(), null);
    }

    /**
     * 退款单表单快照（BP-03）。
     *
     * <p>20261103-chenweihua：审批人看的是提交那一刻的退款单内容。
     * 键名与前端《退款审批》页的列定义一一对应（approvalMeta.ts）。
     */
    private String buildRefundFormData(FeCrmRefund refund) {
        var form = JSONUtil.createObj();
        form.set("orderName", refund.getOrderNo());
        form.set("customerName", refund.getCustomerName());
        form.set("contactName", refund.getContactName());
        form.set("refundMethod", refund.getMethod());
        form.set("refundDate", refund.getRefundDate() == null ? null : refund.getRefundDate().toString());
        form.set("amount", refund.getAmount());
        return form.toString();
    }

    /** 审批：单据与审批单状态同步 */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, FinanceApproveCmd cmd) {
        FinanceApprovalStatusEnum target = parseResult(cmd);
        FeCrmRefund refund = requireExists(id);
        if (!FinanceApprovalStatusEnum.APPROVING.getCode().equals(refund.getStatus())) {
            throw new ServiceException("退款单不处于审批中状态，不能审批");
        }
        // 20261104-chenweihua（BP-04）：审批人身份校验收敛到共享守卫。
        // 财务域此前压根没有这一步，而提交时也不写 currentApproverId ——
        // 「谁能审批」100% 只看权限码，任何持 crm:refund:approve 的人都能批任意退款单。
        FeCrmApproval approval = findApproval(refund.getApprovalId());
        approvalActorGuard.assertCanApprove(approval, FinanceUserSupport.currentUserId(), "退款单");
        refund.setStatus(target.getCode());
        // 20261030-chenweihua（BP-11）：退款单没有 approve_time 列（原型《退款管理》也没有「审批时间」列），
        // 审批时间只落在审批单上 —— 不给退款单硬造一个没有来源的时间。
        refundRepository.update(refund);

        // 守卫已保证审批单存在（没有审批单会直接抛错），这里只同步状态
        approval.setStatus(target.getCode());
        approval.setApproveTime(LocalDateTime.now());
        approval.setApproveRemark(cmd.getRemark());
        approvalRepository.update(approval);

        // 20261104-chenweihua（BP-04）：写审批轨迹（退款单动态区）
        recordFlow(refund.getId(), refund.getApprovalId(), toFlowAction(target),
                FinanceApprovalStatusEnum.APPROVING.getCode(), target.getCode(), cmd.getRemark());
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
        cmd.setBizType(CrmDocDomainEnum.REFUND.getCode());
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
    private FeCrmRefund requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("退款单 id 不能为空");
        }
        FeCrmRefund exist = refundRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("退款单不存在或已删除");
        }
        // 20261106-chenweihua（审计 B1，CWE-639）：与回款/发票/费用同因同治，口径见 CrmScopeGuard
        CrmScopeGuard.assertScope(exist, "退款单",
                FeCrmRefund::getId,
                FeCrmRefund::getOwnerId,
                FeCrmRefund::getDeptId,
                null,
                null);
        return exist;
    }

    /** 新建校验：单号、金额、退款日期必填，金额必须为正 */
    private void validateForCreate(RefundCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("退款单信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getRefundNo())) {
            throw new ServiceException("退款单号不能为空");
        }
        if (cmd.getAmount() == null) {
            throw new ServiceException("退款金额不能为空");
        }
        if (cmd.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("退款金额必须大于 0");
        }
        if (cmd.getRefundDate() == null) {
            throw new ServiceException("退款日期不能为空");
        }
    }

    /**
     * 列表查询前的准备：数据权限收敛。
     *
     * <p>20261030-chenweihua（BP-11）：口径收在 {@link CrmFinanceSupport}，
     * 应用服务与导出取数共用同一份。
     */
    private RefundQuery prepareQuery(RefundQuery query) {
        return financeSupport.prepareRefundQuery(query);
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
