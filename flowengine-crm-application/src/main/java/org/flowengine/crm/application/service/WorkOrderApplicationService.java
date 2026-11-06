package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CrmApprovalFlowCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.application.cmd.CrmDocDetailCmd;
import org.flowengine.crm.application.cmd.WorkOrderCmd;
import org.flowengine.crm.application.cmd.WorkOrderFinishCmd;
import org.flowengine.crm.application.cmd.WorkOrderReturnCmd;
import org.flowengine.crm.application.cmd.WorkOrderTransferCmd;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmWorkOrder;
import org.flowengine.crm.domain.enums.CrmDocDomainEnum;
import org.flowengine.crm.domain.enums.CrmFlowActionEnum;
import org.flowengine.crm.domain.enums.WorkOrderPriorityEnum;
import org.flowengine.crm.domain.enums.WorkOrderStatusEnum;
import org.flowengine.crm.domain.enums.WorkOrderTypeEnum;
import org.flowengine.crm.domain.query.WorkOrderQuery;
import org.flowengine.crm.domain.repository.FeCrmWorkOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 工单应用服务。
 * 20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 §1.1：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>状态机只在应用层落一次</b>：完结 / 退回 / 转办三个动作都走
 * {@link WorkOrderStatusEnum} 的流转判定，业务规则不写在 Controller，也不写在仓储里。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmWorkOrderApplicationService")
@RequiredArgsConstructor
public class WorkOrderApplicationService {

    private final FeCrmWorkOrderRepository workOrderRepository;

    /**
     * 20261104-chenweihua（BP-04）：工单操作流水。
     * 工单详情页的动态区此前只能写死文案（「待后端补流水表后才能逐条还原」）。
     */
    private final CrmApprovalFlowApplicationService approvalFlowApplicationService;

    /** 20261104-chenweihua（BP-04）：统一单据详情（状态 + 可执行动作 + 操作轨迹） */
    private final CrmDocDetailApplicationService docDetailApplicationService;

    /** 分页上限：防止前端传 pageSize=100000 把整表拖出来 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 默认每页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** /list 接口的返回条数上限 */
    private static final int MAX_LIST_SIZE = 200;

    /** 工单编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String ORDER_NO_PREFIX = "WO";

    /**
     * 工单分页。
     * 20261026-chenweihua：pageSize 强制收敛到 200 —— 不设上限的话
     * 一次误操作就能把几十万行工单全查出来拖垮数据库。
     * 20261106-chenweihua（审计 C-2 / M-4）：工单的归属在两个列上（发起人 creator_id、
     * 受理人 handler_id），所以口径写进 visibleToId 由仓储拼成 (creator_id=? OR handler_id=?)；
     * 前端三个页签走各自的显式列（我发起的→creatorId，我处理的→handlerId），
     * 显式条件优先于口径，见 CrmDataScopeResolver 规则一。
     */
    public PageResult<FeCrmWorkOrder> page(int pageNum, int pageSize, WorkOrderQuery query) {
        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        return workOrderRepository.selectPage(safePageNum, safePageSize, applyOwnerScope(query));
    }

    /** 工单列表（下拉选择用），条数上限 200 */
    public List<FeCrmWorkOrder> list(WorkOrderQuery query) {
        List<FeCrmWorkOrder> list = workOrderRepository.selectList(applyOwnerScope(query));
        return list.size() > MAX_LIST_SIZE ? list.subList(0, MAX_LIST_SIZE) : list;
    }

    /** 工单详情，不存在抛业务异常 */
    public FeCrmWorkOrder detail(Long id) {
        return requireExists(id);
    }

    /**
     * 单据详情（BP-04）：工单主体 + 状态 + 可执行动作 + 操作轨迹。
     *
     * <p>20261104-chenweihua：工单没有审批单，所以轨迹为空数组而不是 null；
     * 可执行动作按工单状态机（pending / returned / finished）给出。
     */
    public CrmDocDetailVO docDetail(Long id) {
        FeCrmWorkOrder workOrder = requireExists(id);
        CrmDocDetailCmd cmd = new CrmDocDetailCmd();
        cmd.setDomain(CrmDocDomainEnum.WORK_ORDER);
        cmd.setDocId(workOrder.getId());
        cmd.setStatus(workOrder.getStatus());
        cmd.setDoc(workOrder);
        cmd.setOwnerId(workOrder.getCreatorId());
        return docDetailApplicationService.build(cmd);
    }

    /**
     * 新建工单。
     * 20261026-chenweihua：编号允许前端不传，由服务端生成 ——
     * 工单编号要唯一且可排序，让前端各自拼字符串必然出现重号。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(WorkOrderCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("工单信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getTitle())) {
            throw new ServiceException("工单标题不能为空");
        }
        FeCrmWorkOrder entity = new FeCrmWorkOrder();
        entity.setOrderNo(StringUtils.isBlank(cmd.getOrderNo()) ? generateOrderNo() : cmd.getOrderNo());
        entity.setTitle(cmd.getTitle());
        entity.setOrderType(resolveOrderType(cmd.getOrderType()));
        entity.setCustomerId(cmd.getCustomerId());
        entity.setCustomerName(cmd.getCustomerName());
        entity.setContactId(cmd.getContactId());
        entity.setContactName(cmd.getContactName());
        entity.setStatus(WorkOrderStatusEnum.PENDING.getCode());
        entity.setPriority(resolvePriority(cmd.getPriority()));
        entity.setContent(cmd.getContent());
        entity.setProcessResult(cmd.getProcessResult());
        entity.setHandlerId(cmd.getHandlerId());
        entity.setHandlerName(cmd.getHandlerName());
        entity.setCreatorId(cmd.getCreatorId() != null ? cmd.getCreatorId() : currentUserId());
        entity.setCreatorName(cmd.getCreatorName());
        entity.setDeptId(cmd.getDeptId());
        entity.setFinishTime(cmd.getFinishTime());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag("0");
        return workOrderRepository.insert(entity);
    }

    /**
     * 修改工单。
     * 20261026-chenweihua：状态变更在这里也走状态机判定 ——
     * 否则前端直接改 status 就能绕过「被退回不可直接完结」这条规则。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(WorkOrderCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("工单 id 不能为空");
        }
        FeCrmWorkOrder exist = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getStatus()) && !cmd.getStatus().equals(exist.getStatus())) {
            assertTransition(exist, cmd.getStatus());
        }
        exist.setOrderNo(StringUtils.isBlank(cmd.getOrderNo()) ? exist.getOrderNo() : cmd.getOrderNo());
        exist.setTitle(StringUtils.isBlank(cmd.getTitle()) ? exist.getTitle() : cmd.getTitle());
        exist.setOrderType(StringUtils.isBlank(cmd.getOrderType()) ? exist.getOrderType() : cmd.getOrderType());
        exist.setPriority(StringUtils.isBlank(cmd.getPriority()) ? exist.getPriority() : cmd.getPriority());
        exist.setCustomerId(cmd.getCustomerId());
        exist.setCustomerName(cmd.getCustomerName());
        exist.setContactId(cmd.getContactId());
        exist.setContactName(cmd.getContactName());
        exist.setContent(cmd.getContent());
        exist.setProcessResult(cmd.getProcessResult());
        exist.setHandlerId(cmd.getHandlerId());
        exist.setHandlerName(cmd.getHandlerName());
        exist.setDeptId(cmd.getDeptId());
        exist.setFinishTime(cmd.getFinishTime());
        exist.setRemark(cmd.getRemark());
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            exist.setStatus(cmd.getStatus());
            // 走编辑接口直接置为已完结时补齐完结时间：
            // 否则会出现「状态已完结但 finish_time 为空」的记录，
            // 工单时效统计（按完结时间算时长）会算出负数或空值。
            if (WorkOrderStatusEnum.FINISHED.getCode().equals(cmd.getStatus()) && exist.getFinishTime() == null) {
                exist.setFinishTime(LocalDateTime.now());
            }
        }
        workOrderRepository.update(exist);
    }

    /**
     * 逻辑删除工单。
     * 20261026-chenweihua：待处理不可删除 —— 工单刚建出来还没人接，
     * 处理人还没开始做事就把单子删掉，抄送人和发起人都收不到任何交代，
     * 只能靠「工单去哪了」去问人。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmWorkOrder exist = requireExists(id);
        WorkOrderStatusEnum current = resolveStatus(exist.getStatus());
        if (current == WorkOrderStatusEnum.PENDING) {
            throw new ServiceException("待处理的工单不允许删除");
        }
        workOrderRepository.deleteById(exist.getId());
    }

    /**
     * 完结工单：status=finished，回填 finish_time 与 process_result。
     * 20261026-chenweihua：只有 pending 能完结 —— 被退回（returned）的工单
     * 说明处理过程有问题，必须先退回 pending 重新处理，不能一步跳到完结。
     */
    @Transactional(rollbackFor = Exception.class)
    public void finish(Long id, WorkOrderFinishCmd cmd) {
        FeCrmWorkOrder exist = requireExists(id);
        WorkOrderStatusEnum current = resolveStatus(exist.getStatus());
        if (current != WorkOrderStatusEnum.PENDING) {
            throw new ServiceException("工单当前状态为「" + current.getLabel() + "」，不允许完结");
        }
        exist.setStatus(WorkOrderStatusEnum.FINISHED.getCode());
        exist.setFinishTime(LocalDateTime.now());
        exist.setProcessResult(cmd == null ? null : cmd.getResult());
        workOrderRepository.update(exist);
        // 20261104-chenweihua（BP-04）：记操作轨迹（工单动态区）
        recordFlow(exist, CrmFlowActionEnum.FINISH.getCode(),
                WorkOrderStatusEnum.PENDING.getCode(), WorkOrderStatusEnum.FINISHED.getCode(),
                cmd == null ? null : cmd.getResult());
    }

    /**
     * 退回工单：status=returned，remark 记录退回原因。
     */
    @Transactional(rollbackFor = Exception.class)
    public void returnOrder(Long id, WorkOrderReturnCmd cmd) {
        FeCrmWorkOrder exist = requireExists(id);
        WorkOrderStatusEnum current = resolveStatus(exist.getStatus());
        if (current != WorkOrderStatusEnum.PENDING) {
            throw new ServiceException("工单当前状态为「" + current.getLabel() + "」，不允许退回");
        }
        exist.setStatus(WorkOrderStatusEnum.RETURNED.getCode());
        exist.setRemark(cmd == null ? null : cmd.getRemark());
        workOrderRepository.update(exist);
        // 20261104-chenweihua（BP-04）：记操作轨迹（工单动态区）
        recordFlow(exist, CrmFlowActionEnum.RETURN_ORDER.getCode(),
                WorkOrderStatusEnum.PENDING.getCode(), WorkOrderStatusEnum.RETURNED.getCode(),
                cmd == null ? null : cmd.getRemark());
    }

    /**
     * 转他人处理：只改处理人，不改状态。
     * 20261026-chenweihua：remark 追加而不是覆盖 ——
     * 退回原因写在同一个字段里，覆盖掉就再也看不到工单为什么被打回。
     */
    @Transactional(rollbackFor = Exception.class)
    public void transfer(Long id, WorkOrderTransferCmd cmd) {
        if (cmd == null || cmd.getHandlerId() == null) {
            throw new ServiceException("处理人不能为空");
        }
        FeCrmWorkOrder exist = requireExists(id);
        WorkOrderStatusEnum current = resolveStatus(exist.getStatus());
        if (current == WorkOrderStatusEnum.FINISHED) {
            throw new ServiceException("已完结的工单不能再转办");
        }
        exist.setHandlerId(cmd.getHandlerId());
        exist.setHandlerName(cmd.getHandlerName());
        exist.setRemark(appendRemark(exist.getRemark(), cmd.getRemark()));
        workOrderRepository.update(exist);
        // 20261104-chenweihua（BP-04）：记操作轨迹（转办不改状态，前后状态相同）
        recordFlow(exist, CrmFlowActionEnum.TRANSFER_HANDLER.getCode(),
                current.getCode(), current.getCode(),
                "转交给 " + cmd.getHandlerName() + (cmd.getRemark() == null ? "" : "：" + cmd.getRemark()));
    }

    /**
     * 记一条工单操作轨迹（BP-04）。
     *
     * <p>工单没有审批单，所以 approvalId 留空；bizType 用 work_order。
     */
    private void recordFlow(FeCrmWorkOrder workOrder, String action, String fromStatus, String toStatus, String remark) {
        CrmApprovalFlowCmd cmd = new CrmApprovalFlowCmd();
        cmd.setBizType(CrmDocDomainEnum.WORK_ORDER.getCode());
        cmd.setBizId(workOrder.getId());
        cmd.setAction(action);
        cmd.setFromStatus(fromStatus);
        cmd.setToStatus(toStatus);
        cmd.setRemark(remark);
        approvalFlowApplicationService.record(cmd);
    }

    /** 状态流转合法性判定 */
    private void assertTransition(FeCrmWorkOrder exist, String targetStatus) {
        WorkOrderStatusEnum current = resolveStatus(exist.getStatus());
        WorkOrderStatusEnum target = WorkOrderStatusEnum.ofCode(targetStatus);
        if (target == null) {
            throw new ServiceException("工单状态「" + targetStatus + "」不合法");
        }
        if (!current.canTransitionTo(target)) {
            throw new ServiceException("工单状态不允许从「" + current.getLabel() + "」变更为「" + target.getLabel() + "」");
        }
    }

    /** 解析工单状态，脏数据直接报错而不是静默当成 pending */
    private WorkOrderStatusEnum resolveStatus(String status) {
        WorkOrderStatusEnum current = WorkOrderStatusEnum.ofCode(status);
        if (current == null) {
            throw new ServiceException("工单状态「" + status + "」不合法");
        }
        return current;
    }

    private String resolveOrderType(String orderType) {
        if (StringUtils.isBlank(orderType)) {
            return WorkOrderTypeEnum.NORMAL.getCode();
        }
        if (WorkOrderTypeEnum.ofCode(orderType) == null) {
            throw new ServiceException("工单类型「" + orderType + "」不合法");
        }
        return orderType;
    }

    private String resolvePriority(String priority) {
        if (StringUtils.isBlank(priority)) {
            return WorkOrderPriorityEnum.NORMAL.getCode();
        }
        if (WorkOrderPriorityEnum.ofCode(priority) == null) {
            throw new ServiceException("工单优先级「" + priority + "」不合法");
        }
        return priority;
    }

    /**
     * 生成工单编号：WO + 雪花 ID。
     * 20261026-chenweihua：用雪花 ID 而不是「时间戳 + 随机数」——
     * 雪花 ID 天然全局唯一且单调递增，编号按创建顺序排序时不需要再拼时间戳，
     * 随机后缀在并发建单下仍存在理论撞号。
     */
    private String generateOrderNo() {
        return ORDER_NO_PREFIX + SnowflakeIdUtils.nextIdStr();
    }

    /** 追加备注，保留历史痕迹 */
    private String appendRemark(String origin, String append) {
        if (StringUtils.isBlank(append)) {
            return origin;
        }
        if (StringUtils.isBlank(origin)) {
            return append;
        }
        return origin + " | " + append;
    }

    private FeCrmWorkOrder requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("工单 id 不能为空");
        }
        FeCrmWorkOrder exist = workOrderRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("工单不存在或已删除");
        }
        // 20261106-chenweihua（审计 C-2）：受理人算第二归属位 —— 售后与发起部门常不在同一个部门，
        // 只按发起人收口会把「接单→处理→完结」这条链路整个挡掉。
        CrmScopeGuard.assertScope(exist, "工单",
                FeCrmWorkOrder::getId, FeCrmWorkOrder::getCreatorId, FeCrmWorkOrder::getHandlerId,
                FeCrmWorkOrder::getDeptId, null, null);
        return exist;
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>归属写进 visibleToId 而不是 ownerId：工单「算我的」有两个列（我发起的 / 我处理的），
     * 单列槽表达不出来，此前那个 ownerId 名义上是归属、实现上偷偷映射到处理人，
     * 于是「我发起的」根本筛不出来，未分配处理人的工单还会在收敛后直接消失。
     *
     * <p>页签或筛选里已经点名了某个发起人/受理人时按「显式条件优先」放行收敛 ——
     * 主管要查下属处理的工单，本来就是数据权限之外的正常用法，不该被默认口径挡成空集。
     */
    private WorkOrderQuery applyOwnerScope(WorkOrderQuery query) {
        WorkOrderQuery effective = query == null ? new WorkOrderQuery() : query;
        boolean explicitPersonFilter = effective.getCreatorId() != null || effective.getHandlerId() != null;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getVisibleToId,
                effective::setVisibleToId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true,
                explicitPersonFilter);
        return effective;
    }

    /** 当前登录人；定时任务 / 免登链路取不到时返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
