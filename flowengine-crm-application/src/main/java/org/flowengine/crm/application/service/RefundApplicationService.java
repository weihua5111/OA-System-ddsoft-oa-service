package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.FinanceApproveCmd;
import org.flowengine.crm.application.cmd.RefundCmd;
import org.flowengine.crm.application.support.FinanceUserSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmRefund;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.query.RefundQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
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

    /** 审批单的业务类型：退款 */
    private static final String BIZ_TYPE_REFUND = "refund";

    private static final int MAX_PAGE_SIZE = 200;

    private static final int DEFAULT_PAGE_SIZE = 10;

    public PageResult<FeCrmRefund> page(int pageNum, int pageSize, RefundQuery query) {
        return refundRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                withOwnerScope(query));
    }

    public List<FeCrmRefund> list(RefundQuery query) {
        List<FeCrmRefund> rows = refundRepository.selectList(withOwnerScope(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    public FeCrmRefund detail(Long id) {
        return requireExists(id);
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
        refund.setDelFlag("0");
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
        approval.setApplicantId(FinanceUserSupport.currentUserId());
        approval.setApplicantName(FinanceUserSupport.currentUserName());
        approval.setDeptId(FinanceUserSupport.currentDeptId());
        approval.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        approval.setApplyTime(LocalDateTime.now());
        Long approvalId = approvalRepository.insert(approval);

        refund.setApprovalId(approvalId);
        refund.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        refundRepository.update(refund);
    }

    /** 审批：单据与审批单状态同步 */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, FinanceApproveCmd cmd) {
        FinanceApprovalStatusEnum target = parseResult(cmd);
        FeCrmRefund refund = requireExists(id);
        if (!FinanceApprovalStatusEnum.APPROVING.getCode().equals(refund.getStatus())) {
            throw new ServiceException("退款单不处于审批中状态，不能审批");
        }
        refund.setStatus(target.getCode());
        refundRepository.update(refund);

        if (refund.getApprovalId() == null) {
            return;
        }
        FeCrmApproval approval = approvalRepository.selectById(refund.getApprovalId());
        if (approval == null) {
            log.warn("审批单 {} 不存在，无法同步状态", refund.getApprovalId());
            return;
        }
        approval.setStatus(target.getCode());
        approval.setApproveTime(LocalDateTime.now());
        approval.setApproveRemark(cmd.getRemark());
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

    /** 存在性校验：不存在抛业务异常 */
    private FeCrmRefund requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("退款单 id 不能为空");
        }
        FeCrmRefund exist = refundRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("退款单不存在或已删除");
        }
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

    /** owner 类资源的数据权限收敛 */
    private RefundQuery withOwnerScope(RefundQuery query) {
        RefundQuery effective = query == null ? new RefundQuery() : query;
        if (effective.getOwnerId() == null && !FinanceUserSupport.isSuperAdmin()) {
            Long userId = FinanceUserSupport.currentUserId();
            if (userId != null) {
                effective.setOwnerId(userId);
            }
        }
        return effective;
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
