package org.flowengine.crm.application.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.ApprovalActionCmd;
import org.flowengine.crm.application.cmd.OpportunityConvertCmd;
import org.flowengine.crm.application.cmd.OrderCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.enums.ApprovalActionEnum;
import org.flowengine.crm.domain.enums.ApprovalBizTypeEnum;
import org.flowengine.crm.domain.enums.ApprovalStatusEnum;
import org.flowengine.crm.domain.enums.OrderDeliveryStatusEnum;
import org.flowengine.crm.domain.enums.OrderPayStatusEnum;
import org.flowengine.crm.domain.enums.OrderStatusEnum;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.flowengine.crm.domain.query.OrderQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>订单状态与审批单状态同源</b>：提交审批建审批单并把订单置审批中，
 * 审批与撤销把两边一起改。两边各改各的必然出现「审批已通过、订单还在审批中」，
 * 而这种分裂在业务上无法自愈 —— 没人会记得去手工改一次订单状态。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmOrderApplicationService")
@RequiredArgsConstructor
public class OrderApplicationService {

    private final FeCrmOrderRepository orderRepository;

    private final FeCrmApprovalRepository approvalRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 取不到登录人时的兜底负责人：恒不匹配任何真实用户 */
    private static final long UNKNOWN_OWNER_ID = -1L;

    /** 订单编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String ORDER_NO_PREFIX = "ORD";

    /** 审批单号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String APPROVAL_NO_PREFIX = "APV";

    /** 分页查订单 */
    public PageResult<FeCrmOrder> page(int pageNum, int pageSize, OrderQuery query) {
        applyOwnerScope(query);
        int page = pageNum < 1 ? 1 : pageNum;
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        return orderRepository.selectPage(page, size, query);
    }

    /** 查订单列表（下拉选择用） */
    public List<FeCrmOrder> list(OrderQuery query) {
        applyOwnerScope(query);
        return orderRepository.selectList(query);
    }

    /** 订单详情 */
    public FeCrmOrder detail(Long id) {
        FeCrmOrder exist = requireExists(id);
        // 安全整改（SEC-29-05）：订单含金额/客户/产品明细，此前只校验存在性即可按 id 枚举读取
        assertScope(exist);
        return exist;
    }

    /**
     * 判断商机是否已经转过订单。
     * 20261026-chenweihua：这里刻意不走数据范围收敛 ——
     * 「这个商机有没有订单」是单据本身的事实，跟当前登录人能不能看见那条订单无关；
     * 一旦收敛，非超管在别的同事名下有订单的商机就会被误判成「没转过」而允许删除。
     *
     * @param opportunityId 商机 id
     * @return 是否存在关联订单
     */
    public boolean existsByOpportunity(Long opportunityId) {
        if (opportunityId == null) {
            return false;
        }
        OrderQuery query = new OrderQuery();
        query.setOpportunityId(opportunityId);
        return !orderRepository.selectList(query).isEmpty();
    }

    /**
     * 新建订单。
     * 20261026-chenweihua：订单号由服务端按雪花 id 生成而不是让前端传 ——
     * 前端传的编号会被并发提交撞号，且撞号后没法判断是哪条单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(OrderCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("订单信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getOrderName())) {
            throw new ServiceException("订单名称不能为空");
        }
        if (cmd.getCustomerId() == null) {
            throw new ServiceException("所属客户不能为空");
        }
        if (cmd.getOwnerId() == null) {
            throw new ServiceException("负责人不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmOrder order = new FeCrmOrder();
        order.setId(id);
        order.setOrderNo(StringUtils.isBlank(cmd.getOrderNo()) ? ORDER_NO_PREFIX + id : cmd.getOrderNo());
        order.setOrderName(cmd.getOrderName());
        order.setCustomerId(cmd.getCustomerId());
        order.setCustomerName(cmd.getCustomerName());
        order.setOpportunityId(cmd.getOpportunityId());
        order.setOpportunityName(cmd.getOpportunityName());
        order.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        order.setProducts(toJsonText(cmd.getProducts(), "[]"));
        order.setOrderStatus(normalizeOrderStatus(cmd.getOrderStatus(), OrderStatusEnum.UNSUBMITTED.getCode()));
        order.setPayStatus(normalizePayStatus(cmd.getPayStatus()));
        order.setDeliveryStatus(normalizeDeliveryStatus(cmd.getDeliveryStatus()));
        order.setOrderDate(cmd.getOrderDate() == null ? LocalDate.now() : cmd.getOrderDate());
        order.setDeliveryDate(cmd.getDeliveryDate());
        order.setOwnerId(cmd.getOwnerId());
        order.setOwnerName(cmd.getOwnerName());
        order.setDeptId(cmd.getDeptId());
        order.setTeam(toJsonText(cmd.getTeam(), "[]"));
        order.setRemark(cmd.getRemark());
        fillAuditFields(order);
        orderRepository.insert(order);
        return order.getId();
    }

    /**
     * 商机转订单。
     * 20261026-chenweihua：客户、金额、产品、负责人全部从商机带过来，
     * 只补订单独有的下单日期 / 交付日期 / 备注 —— 这三样在商机里没有对应概念。
     *
     * @param opportunity 来源商机
     * @param cmd 转单补充信息，可为空
     * @return 新订单 id
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFromOpportunity(FeCrmOpportunity opportunity, OpportunityConvertCmd cmd) {
        if (opportunity == null) {
            throw new ServiceException("商机信息不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmOrder order = new FeCrmOrder();
        order.setId(id);
        order.setOrderNo(ORDER_NO_PREFIX + id);
        order.setOrderName(opportunity.getOppName());
        order.setCustomerId(opportunity.getCustomerId());
        order.setCustomerName(opportunity.getCustomerName());
        order.setOpportunityId(opportunity.getId());
        order.setOpportunityName(opportunity.getOppName());
        order.setAmount(opportunity.getAmount() == null ? BigDecimal.ZERO : opportunity.getAmount());
        order.setProducts(opportunity.getProducts() == null ? "[]" : opportunity.getProducts());
        order.setOrderStatus(OrderStatusEnum.UNSUBMITTED.getCode());
        order.setPayStatus(OrderPayStatusEnum.UNPAID.getCode());
        order.setDeliveryStatus(OrderDeliveryStatusEnum.UNDELIVERED.getCode());
        order.setOrderDate(cmd != null && cmd.getOrderDate() != null ? cmd.getOrderDate() : LocalDate.now());
        order.setDeliveryDate(cmd == null ? null : cmd.getDeliveryDate());
        order.setOwnerId(opportunity.getOwnerId());
        order.setOwnerName(opportunity.getOwnerName());
        order.setDeptId(opportunity.getDeptId());
        order.setTeam(opportunity.getTeam() == null ? "[]" : opportunity.getTeam());
        order.setRemark(cmd == null ? opportunity.getRemark() : cmd.getRemark());
        fillAuditFields(order);
        orderRepository.insert(order);
        return order.getId();
    }

    /**
     * 修改订单。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(OrderCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("订单 id 不能为空");
        }
        FeCrmOrder order = requireExists(cmd.getId());
        // 安全整改（SEC-29-05）：编辑受数据范围约束
        assertScope(order);
        if (StringUtils.isNotBlank(cmd.getOrderName())) {
            order.setOrderName(cmd.getOrderName());
        }
        if (cmd.getCustomerId() != null) {
            order.setCustomerId(cmd.getCustomerId());
        }
        if (cmd.getCustomerName() != null) {
            order.setCustomerName(cmd.getCustomerName());
        }
        if (cmd.getOpportunityId() != null) {
            order.setOpportunityId(cmd.getOpportunityId());
        }
        if (cmd.getOpportunityName() != null) {
            order.setOpportunityName(cmd.getOpportunityName());
        }
        if (cmd.getAmount() != null) {
            order.setAmount(cmd.getAmount());
        }
        if (cmd.getProducts() != null) {
            order.setProducts(toJsonText(cmd.getProducts(), order.getProducts()));
        }
        if (StringUtils.isNotBlank(cmd.getOrderStatus())) {
            order.setOrderStatus(normalizeOrderStatus(cmd.getOrderStatus(), order.getOrderStatus()));
        }
        if (StringUtils.isNotBlank(cmd.getPayStatus())) {
            order.setPayStatus(normalizePayStatus(cmd.getPayStatus()));
        }
        if (StringUtils.isNotBlank(cmd.getDeliveryStatus())) {
            order.setDeliveryStatus(normalizeDeliveryStatus(cmd.getDeliveryStatus()));
        }
        if (cmd.getOrderDate() != null) {
            order.setOrderDate(cmd.getOrderDate());
        }
        if (cmd.getDeliveryDate() != null) {
            order.setDeliveryDate(cmd.getDeliveryDate());
        }
        if (cmd.getOwnerId() != null) {
            order.setOwnerId(cmd.getOwnerId());
        }
        if (cmd.getOwnerName() != null) {
            order.setOwnerName(cmd.getOwnerName());
        }
        if (cmd.getDeptId() != null) {
            order.setDeptId(cmd.getDeptId());
        }
        if (cmd.getTeam() != null) {
            order.setTeam(toJsonText(cmd.getTeam(), order.getTeam()));
        }
        if (cmd.getRemark() != null) {
            order.setRemark(cmd.getRemark());
        }
        order.setUpdateBy(currentUserId());
        orderRepository.update(order);
    }

    /**
     * 逻辑删除订单。
     * 20261026-chenweihua：审批中和已通过不可删除 —— 审批通过的订单是营收与开票回款的依据，
     * 删掉之后订单金额与回款计划永久对不上；审批中的删了，审批单会变成查无此单的孤儿审批。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmOrder order = requireExists(id);
        // 安全整改（SEC-29-05）：删除受数据范围约束，不能删他人订单
        assertScope(order);
        OrderStatusEnum current = OrderStatusEnum.ofCode(order.getOrderStatus());
        if (current == OrderStatusEnum.APPROVING || current == OrderStatusEnum.APPROVED) {
            throw new ServiceException("订单当前状态「"
                    + (current == null ? order.getOrderStatus() : current.getLabel()) + "」不允许删除");
        }
        orderRepository.deleteById(id);
    }

    /**
     * 提交审批。
     * 20261026-chenweihua：建审批单与把订单置审批中在同一个事务里 ——
     * 只建单不置状态的话，订单会一直停在「未提交」而审批单已在流转，
     * 审批人批完了，订单还是进不了下一步。
     *
     * @param id 订单 id
     * @return 新建的审批单 id
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submit(Long id) {
        FeCrmOrder order = requireExists(id);
        // 安全整改（SEC-29-05）：提交审批会以订单归属人名义生成审批单（applicantId=ownerId），
        // 不校验范围等于替他人发起审批流程
        assertScope(order);
        OrderStatusEnum current = OrderStatusEnum.ofCode(order.getOrderStatus());
        if (current != OrderStatusEnum.UNSUBMITTED && current != OrderStatusEnum.RETURNED) {
            throw new ServiceException("订单当前状态「" + (current == null ? order.getOrderStatus() : current.getLabel())
                    + "」不允许提交审批");
        }
        if (findPendingApproval(order.getId()) != null) {
            throw new ServiceException("该订单已有待审批的审批单，请勿重复提交");
        }
        Long approvalId = IdWorker.getId();
        FeCrmApproval approval = new FeCrmApproval();
        approval.setId(approvalId);
        approval.setSerialNo(APPROVAL_NO_PREFIX + approvalId);
        approval.setBizType(ApprovalBizTypeEnum.ORDER.getCode());
        approval.setBizId(order.getId());
        approval.setBizName(order.getOrderName());
        approval.setBizAmount(order.getAmount());
        approval.setApplicantId(order.getOwnerId());
        approval.setApplicantName(order.getOwnerName());
        approval.setDeptId(order.getDeptId());
        approval.setStatus(ApprovalStatusEnum.APPROVING.getCode());
        approval.setApplyTime(LocalDateTime.now());
        approval.setFormData(buildOrderFormData(order));
        fillApprovalAuditFields(approval);
        approvalRepository.insert(approval);

        order.setOrderStatus(OrderStatusEnum.APPROVING.getCode());
        order.setUpdateBy(currentUserId());
        orderRepository.update(order);
        return approvalId;
    }

    /**
     * 审批订单。
     * 20261026-chenweihua：审批单与订单一起改，审批结果编码与订单状态编码同源，
     * 所以「审批通过 → 订单已通过」不需要额外映射表。
     *
     * @param id 订单 id
     * @param cmd 审批动作
     */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, ApprovalActionCmd cmd) {
        FeCrmOrder order = requireExists(id);
        OrderStatusEnum current = OrderStatusEnum.ofCode(order.getOrderStatus());
        if (current == null || !current.isApproving()) {
            throw new ServiceException("订单当前状态「" + (current == null ? order.getOrderStatus() : current.getLabel())
                    + "」不在审批中，不能审批");
        }
        ApprovalActionEnum action = requireAction(cmd);
        FeCrmApproval approval = findPendingApproval(order.getId());
        // 安全整改（SEC-29-06）：审批人身份校验。
        // 此前「谁能审批」只由 crm:order:approve 权限码决定，任何持该权限的人都能批任意订单，
        // 包括批自己提交的订单（applicantId == 当前人）——四眼原则形同虚设。
        //
        // 采取「已配置则强制」而非「一律强制」：submit 当前并未写入 currentApproverId
        // （审批单只有 applicantId/deptId），若直接要求等于把整条审批流全部堵死。
        // 因此这里在字段有值时严格校验（防后续接入审批人指派后被绕过），
        // 无值时放行但打 WARN —— 把「未指派审批人」这件事暴露到日志里，
        // 而不是让它静默通过。指派审批人后本校验自动生效，无需再改这里。
        if (approval != null && approval.getCurrentApproverId() != null) {
            Long actorId = currentUserId();
            if (!approval.getCurrentApproverId().equals(actorId)) {
                log.warn("[CMR·订单] 非指派审批人尝试审批，已拒绝: orderId={}, approvalId={}, 指派人={}, 当前人={}",
                        order.getId(), approval.getId(), approval.getCurrentApproverId(), actorId);
                throw new ServiceException("该审批单不是指派给您审批的", 403);
            }
        } else if (approval != null) {
            log.warn("[CMR·订单] 审批单未指派审批人，任何持 crm:order:approve 权限者均可审批: orderId={}, approvalId={}",
                    order.getId(), approval.getId());
        }
        if (approval == null) {
            throw new ServiceException("该订单没有待审批的审批单，请先提交审批");
        }
        approval.setStatus(action.getCode());
        approval.setApproveTime(LocalDateTime.now());
        approval.setApproveRemark(cmd.getRemark());
        approval.setUpdateBy(currentUserId());
        approvalRepository.update(approval);

        order.setOrderStatus(action.getCode());
        order.setUpdateBy(currentUserId());
        orderRepository.update(order);
    }

    /** 查这张订单当前在途的审批单，没有则返回 null */
    private FeCrmApproval findPendingApproval(Long orderId) {
        ApprovalQuery query = new ApprovalQuery()
                .setBizType(ApprovalBizTypeEnum.ORDER.getCode())
                .setBizId(orderId)
                .setStatus(ApprovalStatusEnum.APPROVING.getCode());
        List<FeCrmApproval> list = approvalRepository.selectList(query);
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 订单表单快照。
     * 20261026-chenweihua：审批人看的是提交那一刻的订单内容，
     * 不是订单表当前值 —— 否则审批期间改了金额，批的是一个数、最终生效的是另一个数。
     */
    private String buildOrderFormData(FeCrmOrder order) {
        var form = JSONUtil.createObj();
        form.set("orderNo", order.getOrderNo());
        form.set("orderName", order.getOrderName());
        form.set("customerId", order.getCustomerId());
        form.set("customerName", order.getCustomerName());
        form.set("amount", order.getAmount());
        form.set("products", parseJson(order.getProducts()));
        form.set("orderDate", order.getOrderDate() == null ? null : order.getOrderDate().toString());
        form.set("payStatus", order.getPayStatus());
        form.set("deliveryStatus", order.getDeliveryStatus());
        form.set("remark", order.getRemark());
        return form.toString();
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

    /**
     * 数据范围守卫：与客户/线索/商机域共用 {@link CrmScopeGuard} 一份口径。
     * 订单无公海语义，isPublicGetter 传 null。
     */
    private void assertScope(FeCrmOrder order) {
        CrmScopeGuard.assertScope(order, "订单",
                FeCrmOrder::getId,
                FeCrmOrder::getOwnerId,
                FeCrmOrder::getDeptId,
                null,
                FeCrmOrder::getTeam);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmOrder requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("订单 id 不能为空");
        }
        FeCrmOrder order = orderRepository.selectById(id);
        if (order == null) {
            throw new ServiceException("订单不存在或已删除");
        }
        return order;
    }

    /** 订单状态取值校验 */
    private String normalizeOrderStatus(String value, String fallback) {
        if (StringUtils.isBlank(value)) {
            return fallback;
        }
        OrderStatusEnum status = OrderStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("订单状态取值非法：" + value);
        }
        return status.getCode();
    }

    /** 付款状态取值校验 */
    private String normalizePayStatus(String value) {
        if (StringUtils.isBlank(value)) {
            return OrderPayStatusEnum.UNPAID.getCode();
        }
        OrderPayStatusEnum status = OrderPayStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("付款状态取值非法：" + value);
        }
        return status.getCode();
    }

    /** 交付状态取值校验 */
    private String normalizeDeliveryStatus(String value) {
        if (StringUtils.isBlank(value)) {
            return OrderDeliveryStatusEnum.UNDELIVERED.getCode();
        }
        OrderDeliveryStatusEnum status = OrderDeliveryStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("交付状态取值非法：" + value);
        }
        return status.getCode();
    }

    /**
     * jsonb 值转库里的 JSON 文本。
     * 20261026-chenweihua：前端可能提交数组也可能提交 JSON 文本，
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
            throw new ServiceException("明细内容格式不正确");
        }
    }

    /** 解析库里的 JSON 文本，解析不了就原样返回 */
    private Object parseJson(String text) {
        if (StringUtils.isBlank(text)) {
            return null;
        }
        try {
            return JSONUtil.parse(text);
        } catch (Exception e) {
            return text;
        }
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmOrder order) {
        Long current = currentUserId();
        order.setCreateBy(current);
        order.setUpdateBy(current);
        order.setDelFlag("0");
        order.setVersion(0);
    }

    /** 落库前的审计字段 */
    private void fillApprovalAuditFields(FeCrmApproval approval) {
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

        /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径统一交给 {@link CrmDataScopeResolver} 解析 ——
     * 各域各写一遍必然分叉（客户域收敛了、订单域没收敛），
     * 分叉在界面上表现为「某些页面看得到别人的数据、某些看不到」，极难定位。
     */
    private void applyOwnerScope(OrderQuery query) {
        if (query == null) {
            return;
        }
        CrmDataScopeResolver.resolve(
                query.getScope(),
                query::getOwnerId,
                query::setOwnerId,
                query::getDeptId,
                query::setDeptId,
                null,
                null,
                true,
                true);
    }
}
