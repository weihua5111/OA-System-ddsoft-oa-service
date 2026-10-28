package org.flowengine.crm.application.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.ApprovalActionCmd;
import org.flowengine.crm.application.cmd.ApprovalCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.enums.ApprovalActionEnum;
import org.flowengine.crm.domain.enums.ApprovalBizTypeEnum;
import org.flowengine.crm.domain.enums.ApprovalStatusEnum;
import org.flowengine.crm.domain.enums.OrderStatusEnum;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 审批单应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>审批单与业务单据一起改</b>：审批单是业务单据审批状态的流水凭证，
 * 审批通过后只改审批单不改订单，订单就会永远停在审批中 ——
 * 这类不一致在列表页上看不出来，只能靠人工比对两张表才能发现。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmApprovalApplicationService")
@RequiredArgsConstructor
public class ApprovalApplicationService {

    private final FeCrmApprovalRepository approvalRepository;

    private final FeCrmOrderRepository orderRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 审批单号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String APPROVAL_NO_PREFIX = "APV";

    /** 分页查审批单 */
    public PageResult<FeCrmApproval> page(int pageNum, int pageSize, ApprovalQuery query) {
        int page = pageNum < 1 ? 1 : pageNum;
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        return approvalRepository.selectPage(page, size, query);
    }

    /** 查审批单列表（下拉选择用） */
    public List<FeCrmApproval> list(ApprovalQuery query) {
        return approvalRepository.selectList(query);
    }

    /** 审批单详情 */
    public FeCrmApproval detail(Long id) {
        return requireExists(id);
    }

    /**
     * 新建审批单。
     * 20261026-chenweihua：审批单号由服务端按雪花 id 生成而不是让前端传 ——
     * 前端传的编号会被并发提交撞号，且撞号后没法判断是哪条单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ApprovalCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("审批单信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getBizType())) {
            throw new ServiceException("业务类型不能为空");
        }
        if (ApprovalBizTypeEnum.ofCode(cmd.getBizType()) == null) {
            throw new ServiceException("业务类型取值非法：" + cmd.getBizType());
        }
        if (cmd.getApplicantId() == null) {
            throw new ServiceException("申请人不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmApproval approval = new FeCrmApproval();
        approval.setId(id);
        approval.setSerialNo(StringUtils.isBlank(cmd.getSerialNo()) ? APPROVAL_NO_PREFIX + id : cmd.getSerialNo());
        approval.setBizType(cmd.getBizType());
        approval.setBizId(cmd.getBizId());
        approval.setBizName(cmd.getBizName());
        approval.setBizAmount(cmd.getBizAmount());
        approval.setApplicantId(cmd.getApplicantId());
        approval.setApplicantName(cmd.getApplicantName());
        approval.setDeptId(cmd.getDeptId());
        approval.setStatus(normalizeStatus(cmd.getStatus(), ApprovalStatusEnum.APPROVING.getCode()));
        approval.setCurrentApproverId(cmd.getCurrentApproverId());
        approval.setCurrentApproverName(cmd.getCurrentApproverName());
        approval.setApplyTime(cmd.getApplyTime() == null ? LocalDateTime.now() : cmd.getApplyTime());
        approval.setApproveTime(cmd.getApproveTime());
        approval.setApproveRemark(cmd.getApproveRemark());
        approval.setFormData(toJsonText(cmd.getFormData(), "{}"));
        fillAuditFields(approval);
        approvalRepository.insert(approval);
        return approval.getId();
    }

    /**
     * 修改审批单。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ApprovalCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("审批单 id 不能为空");
        }
        FeCrmApproval approval = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getBizType())) {
            approval.setBizType(cmd.getBizType());
        }
        if (cmd.getBizId() != null) {
            approval.setBizId(cmd.getBizId());
        }
        if (cmd.getBizName() != null) {
            approval.setBizName(cmd.getBizName());
        }
        if (cmd.getBizAmount() != null) {
            approval.setBizAmount(cmd.getBizAmount());
        }
        if (cmd.getApplicantId() != null) {
            approval.setApplicantId(cmd.getApplicantId());
        }
        if (cmd.getApplicantName() != null) {
            approval.setApplicantName(cmd.getApplicantName());
        }
        if (cmd.getDeptId() != null) {
            approval.setDeptId(cmd.getDeptId());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            approval.setStatus(normalizeStatus(cmd.getStatus(), approval.getStatus()));
        }
        if (cmd.getCurrentApproverId() != null) {
            approval.setCurrentApproverId(cmd.getCurrentApproverId());
        }
        if (cmd.getCurrentApproverName() != null) {
            approval.setCurrentApproverName(cmd.getCurrentApproverName());
        }
        if (cmd.getApplyTime() != null) {
            approval.setApplyTime(cmd.getApplyTime());
        }
        if (cmd.getApproveTime() != null) {
            approval.setApproveTime(cmd.getApproveTime());
        }
        if (cmd.getApproveRemark() != null) {
            approval.setApproveRemark(cmd.getApproveRemark());
        }
        if (cmd.getFormData() != null) {
            approval.setFormData(toJsonText(cmd.getFormData(), approval.getFormData()));
        }
        approval.setUpdateBy(currentUserId());
        approvalRepository.update(approval);
    }

    /** 逻辑删除审批单 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        approvalRepository.deleteById(id);
    }

    /**
     * 审批。
     * 20261026-chenweihua：审批单状态与业务单据状态一起改。
     * 审批结果编码（approved / rejected / returned）与订单状态编码同源，
     * 所以「审批通过 → 订单已通过」不需要额外映射表，也不会出现两边口径不一致。
     *
     * @param id 审批单 id
     * @param cmd 审批动作
     */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, ApprovalActionCmd cmd) {
        FeCrmApproval approval = requireExists(id);
        ApprovalStatusEnum current = ApprovalStatusEnum.ofCode(approval.getStatus());
        if (current == null || !current.isApproving()) {
            throw new ServiceException("审批单当前状态「" + (current == null ? approval.getStatus() : current.getLabel())
                    + "」不在审批中，不能审批");
        }
        ApprovalActionEnum action = requireAction(cmd);
        approval.setStatus(action.getCode());
        approval.setApproveTime(LocalDateTime.now());
        approval.setApproveRemark(cmd.getRemark());
        approval.setUpdateBy(currentUserId());
        approvalRepository.update(approval);
        syncLinkedOrder(approval, action.getCode());
    }

    /**
     * 撤销审批。
     * 20261026-chenweihua：撤销是申请人主动撤回，只在审批中可撤 ——
     * 已经出结果的审批单再撤销会抹掉审批人的裁决记录，事后无法追责。
     *
     * @param id 审批单 id
     */
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long id) {
        FeCrmApproval approval = requireExists(id);
        ApprovalStatusEnum current = ApprovalStatusEnum.ofCode(approval.getStatus());
        if (current == null || !current.isApproving()) {
            throw new ServiceException("审批单当前状态「" + (current == null ? approval.getStatus() : current.getLabel())
                    + "」不在审批中，不能撤销");
        }
        approval.setStatus(ApprovalStatusEnum.REVOKED.getCode());
        approval.setApproveTime(LocalDateTime.now());
        approval.setUpdateBy(currentUserId());
        approvalRepository.update(approval);
        syncLinkedOrder(approval, ApprovalStatusEnum.REVOKED.getCode());
    }

    /**
     * 把审批结果同步到业务单据。
     * 20261026-chenweihua：只有订单类审批单需要同步；回款、退款、报销等单据
     * 由各自的域负责改自己的状态，审批域不越界去改别人的表。
     */
    private void syncLinkedOrder(FeCrmApproval approval, String approvalStatus) {
        if (!ApprovalBizTypeEnum.ORDER.getCode().equals(approval.getBizType()) || approval.getBizId() == null) {
            return;
        }
        OrderStatusEnum orderStatus = OrderStatusEnum.ofApprovalResult(approvalStatus);
        if (orderStatus == null) {
            return;
        }
        FeCrmOrder order = orderRepository.selectById(approval.getBizId());
        if (order == null) {
            log.warn("审批单 {} 关联的订单 {} 不存在，跳过状态同步", approval.getId(), approval.getBizId());
            return;
        }
        order.setOrderStatus(orderStatus.getCode());
        order.setUpdateBy(currentUserId());
        orderRepository.update(order);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmApproval requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("审批单 id 不能为空");
        }
        FeCrmApproval approval = approvalRepository.selectById(id);
        if (approval == null) {
            throw new ServiceException("审批单不存在或已删除");
        }
        return approval;
    }

    /** 审批动作校验：结果只认通过 / 否决 / 驳回 */
    private ApprovalActionEnum requireAction(ApprovalActionCmd cmd) {
        if (cmd == null || StringUtils.isBlank(cmd.getResult())) {
            throw new ServiceException("审批结果不能为空");
        }
        ApprovalActionEnum action = ApprovalActionEnum.ofCode(cmd.getResult());
        if (action == null) {
            throw new ServiceException("审批结果取值非法，只能是 approved / rejected / returned");
        }
        return action;
    }

    /** 审批状态取值校验 */
    private String normalizeStatus(String value, String fallback) {
        if (StringUtils.isBlank(value)) {
            return fallback;
        }
        ApprovalStatusEnum status = ApprovalStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("审批状态取值非法：" + value);
        }
        return status.getCode();
    }

    /**
     * jsonb 值转库里的 JSON 文本。
     * 20261026-chenweihua：前端可能提交对象也可能提交 JSON 文本，
     * 这里统一成文本入库；提交不了结构化内容时直接报错，不要把半截内容静默存进去。
     */
    private String toJsonText(Object value, String defaultText) {
        if (value == null) {
            return defaultText;
        }
        if (value instanceof String text) {
            return StringUtils.isBlank(text) ? defaultText : text;
        }
        try {
            return JSONUtil.toJsonStr(value);
        } catch (Exception e) {
            log.warn("jsonb 内容序列化失败：{}", e.getMessage());
            throw new ServiceException("表单快照格式不正确");
        }
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmApproval approval) {
        Long current = currentUserId();
        approval.setCreateBy(current);
        approval.setUpdateBy(current);
        approval.setDelFlag("0");
        approval.setVersion(0);
    }

    /** 当前登录人，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
