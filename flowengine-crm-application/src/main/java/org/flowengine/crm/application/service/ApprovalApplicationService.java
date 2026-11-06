package org.flowengine.crm.application.service;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.ApprovalActionCmd;
import org.flowengine.crm.application.cmd.ApprovalCmd;
import org.flowengine.crm.application.cmd.CrmApprovalFlowCmd;
import org.flowengine.crm.application.support.CrmApprovalActorGuard;
import org.flowengine.crm.domain.apply.CrmApplyFields;
import org.flowengine.crm.domain.apply.CrmApplyFormValidator;
import org.flowengine.crm.domain.apply.CrmApplyValidationResult;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.enums.ApprovalActionEnum;
import org.flowengine.crm.domain.enums.ApprovalBizTypeEnum;
import org.flowengine.crm.domain.enums.ApprovalStatusEnum;
import org.flowengine.crm.domain.enums.CrmFlowActionEnum;
import org.flowengine.crm.domain.enums.OrderStatusEnum;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审批单应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>审批单与业务单据一起改</b>：审批单是业务单据审批状态的流水凭证，
 * 审批通过后只改审批单不改订单，订单就会永远停在审批中 ——
 * 这类不一致在列表页上看不出来，只能靠人工比对两张表才能发现。
 *
 * <p><b>列表不接通用数据范围解析器</b>（20261106-chenweihua 审计 C-2 豁免档）：
 * 审批的两种视角是「我提交的」与「待我审批的」，库里对应 applicant_id / current_approver_id
 * 两列，且这两个列名就是 ApprovalQuery 的入参 —— 审批人不是发起人，
 * 用「归属人」单一口径收敛必然挡掉其中一个视角。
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

    /**
     * 20261104-chenweihua（BP-04）：审批越权守卫。
     * 此前本服务只校验「必须在审批中」，不校验「谁在批」——
     * 于是任何持 crm:approval:approve 的人都能批任意审批单。
     */
    private final CrmApprovalActorGuard approvalActorGuard;

    /** 20261104-chenweihua（BP-04）：审批动作轨迹（单据动态区的数据源） */
    private final CrmApprovalFlowApplicationService approvalFlowApplicationService;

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
        // 20261103-chenweihua（BP-03）：办公申请单要做表单校验，并把专有字段落到真实列上 ——
        // 此前是零校验透传，前端传什么存什么。
        CrmApplyFields.apply(approval, validateForm(cmd.getBizType(), cmd.getFormData()).getFields());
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
            // 20261103-chenweihua（BP-03）：表单变了就重新校验并重写申请单专有列 ——
            // 只改表单快照不改列，列表上的「请假类型 / 请假天数」就与详情页对不上。
            String bizType = StringUtils.isNotBlank(cmd.getBizType()) ? cmd.getBizType() : approval.getBizType();
            CrmApplyFields.apply(approval, validateForm(bizType, cmd.getFormData()).getFields());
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
        // 20261104-chenweihua（BP-04）：审批人身份校验（此前这里完全没有）。
        approvalActorGuard.assertCanApprove(approval, currentUserId(), "审批单");
        approval.setStatus(action.getCode());
        approval.setApproveTime(LocalDateTime.now());
        approval.setApproveRemark(cmd.getRemark());
        approval.setUpdateBy(currentUserId());
        approvalRepository.update(approval);
        syncLinkedOrder(approval, action.getCode());
        // 20261104-chenweihua（BP-04）：写审批轨迹
        recordFlow(approval, toFlowAction(action), ApprovalStatusEnum.APPROVING.getCode(), action.getCode(), cmd.getRemark());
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
        // 20261104-chenweihua（BP-04）：撤销是**申请人自己**的动作 ——
        // 审批人无权替申请人撤回，否则「撤回」与「否决」在审计时分不开。
        approvalActorGuard.assertCanRevoke(approval, currentUserId(), "审批单");
        approval.setStatus(ApprovalStatusEnum.REVOKED.getCode());
        approval.setApproveTime(LocalDateTime.now());
        approval.setUpdateBy(currentUserId());
        approvalRepository.update(approval);
        syncLinkedOrder(approval, ApprovalStatusEnum.REVOKED.getCode());
        // 20261104-chenweihua（BP-04）：写审批轨迹
        recordFlow(approval, CrmFlowActionEnum.REVOKE.getCode(),
                ApprovalStatusEnum.APPROVING.getCode(), ApprovalStatusEnum.REVOKED.getCode(), null);
    }

    /**
     * 写一条审批轨迹（BP-04）。
     *
     * <p>审批单的 biz_type 可能覆盖多个域，轨迹的 biz_type 直接沿用审批单的，
     * 这样单据详情页按 (biz_type, biz_id) 取轨迹时能一次取全。
     */
    private void recordFlow(FeCrmApproval approval, String action, String fromStatus, String toStatus, String remark) {
        if (approval.getBizId() == null) {
            return;
        }
        CrmApprovalFlowCmd cmd = new CrmApprovalFlowCmd();
        cmd.setApprovalId(approval.getId());
        cmd.setBizType(approval.getBizType());
        cmd.setBizId(approval.getBizId());
        cmd.setAction(action);
        cmd.setFromStatus(fromStatus);
        cmd.setToStatus(toStatus);
        cmd.setRemark(remark);
        approvalFlowApplicationService.record(cmd);
    }

    /**
     * 审批结果 → 轨迹动作（BP-04）。
     *
     * <p>approved / rejected / returned 是「结果落在哪个状态」，
     * approve / reject / return 是「发生了什么动作」，两套词不能混用。
     */
    private String toFlowAction(ApprovalActionEnum action) {
        if (action == ApprovalActionEnum.APPROVED) {
            return CrmFlowActionEnum.APPROVE.getCode();
        }
        if (action == ApprovalActionEnum.REJECTED) {
            return CrmFlowActionEnum.REJECT.getCode();
        }
        return CrmFlowActionEnum.RETURN.getCode();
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

    /**
     * 办公申请单表单校验（BP-03）。
     *
     * <p>校验不通过时把错误清单合成一句话抛出去 —— 前端直接显示，
     * 不用让人自己去猜「到底哪里填错了」。
     */
    private CrmApplyValidationResult validateForm(String bizType, Object formData) {
        CrmApplyValidationResult result = CrmApplyFormValidator.validate(bizType, toFormMap(formData));
        if (!result.valid()) {
            throw new ServiceException(String.join("；", result.getErrors()));
        }
        return result;
    }

    /**
     * 表单内容转成 Map。
     *
     * <p>20261103-chenweihua：前端按契约 §2.1 提交的是对象，
     * 但历史数据里也可能已是 JSON 文本 —— 两种都认，都认不出就报错，
     * 不把半截内容当空表单放过去（那等于放过了所有校验）。
     */
    private Map<String, Object> toFormMap(Object value) {
        if (value == null) {
            return Map.of();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, item) -> result.put(String.valueOf(key), item));
            return result;
        }
        if (value instanceof String text) {
            if (StringUtils.isBlank(text)) {
                return Map.of();
            }
            try {
                JSONObject parsed = JSONUtil.parseObj(text);
                Map<String, Object> result = new LinkedHashMap<>();
                for (String key : parsed.keySet()) {
                    result.put(key, parsed.get(key));
                }
                return result;
            } catch (Exception e) {
                log.warn("表单快照解析失败：{}", e.getMessage());
                throw new ServiceException("表单快照格式不正确");
            }
        }
        throw new ServiceException("表单快照格式不正确");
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
