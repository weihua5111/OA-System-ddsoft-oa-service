package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.domain.enums.PaymentPlanStatusEnum;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.domain.repository.FeCrmPaymentPlanRepository;
import org.flowengine.crm.application.cmd.PaymentPlanCmd;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.application.support.FinanceUserSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 回款计划应用服务。
 * 20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （应用层红线：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>数据权限口径</b>：20261106-chenweihua（审计 B5）修正 —— 此前写的是
 * 「公司级收款计划表，列表不收敛」（契约 §2.2 的免收敛名单），但回款计划带 owner_id（责任人）、
 * 挂在客户与订单下，不在「目标 / 报表 / 审批单 / 部门级统计」名单里；
 * 更要紧的是回款单页收敛、回款计划页不收敛，同一笔应收在两页给出相反的数字。
 * 现在列表 / 详情 / 逾期视图 / 导出统一走 {@link CrmFinanceSupport#preparePaymentPlanQuery}，
 * 只在「按客户或按订单看这一份子资源」时豁免收敛。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmPaymentPlanApplicationService")
@RequiredArgsConstructor
public class PaymentPlanApplicationService {

    private final FeCrmPaymentPlanRepository paymentPlanRepository;

    /**
     * 订单仓储（BP-11）。
     * 20261030-chenweihua：回款计划的「订单总金额」「归属部门」「期次」都取自订单与同订单的其它计划。
     */
    private final FeCrmOrderRepository orderRepository;

    /**
     * 财务聚合列回填（BP-11）。
     * 20261030-chenweihua：未回款金额 / 逾期天数 / 订单总金额不在回款计划表里，
     * 按本页 order_id 一次性取回，不逐行回查。
     */
    private final CrmFinanceSupport financeSupport;

    /** 分页条数上限，超出会拖垮查询 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 默认分页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    public PageResult<FeCrmPaymentPlan> page(int pageNum, int pageSize, PaymentPlanQuery query) {
        PaymentPlanQuery effective = financeSupport.preparePaymentPlanQuery(query);
        PageResult<FeCrmPaymentPlan> result = paymentPlanRepository.selectPage(normalizePageNum(pageNum),
                normalizePageSize(pageSize), effective);
        financeSupport.fillPaymentPlanAggregates(result.getRows());
        return result;
    }

    public List<FeCrmPaymentPlan> list(PaymentPlanQuery query) {
        PaymentPlanQuery effective = financeSupport.preparePaymentPlanQuery(query);
        List<FeCrmPaymentPlan> rows = paymentPlanRepository.selectList(effective);
        List<FeCrmPaymentPlan> limited = rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
        financeSupport.fillPaymentPlanAggregates(limited);
        return limited;
    }

    public FeCrmPaymentPlan detail(Long id) {
        FeCrmPaymentPlan exist = requireExists(id);
        financeSupport.fillPaymentPlanAggregates(List.of(exist));
        return exist;
    }

    /**
     * 逾期计划清单。
     * 20261026-chenweihua：逾期 = 计划日期已过 且 状态仍是待回款/部分回款。
     * 口径落在「日期 + 状态」两个条件上而不是给计划打一个 overdue 标记：
     * 标记需要定时任务每天扫一遍才准，而日期是客观事实，永远不会过期。
     *
     * <p>20261106-chenweihua（审计 B5）：逾期视图与列表视图是同一份资源，
     * 必须共用同一份数据权限口径 —— 否则「列表只给本人的、逾期给全公司的」，
     * 同一页两个数字对不上。逾期条件由本方法设定，覆盖调用方传来的状态与日期。
     *
     * @param query 调用方的筛选条件（含 scope / ownerId / deptId），原地改写
     */
    public List<FeCrmPaymentPlan> overdue(PaymentPlanQuery query) {
        PaymentPlanQuery effective = query == null ? new PaymentPlanQuery() : query;
        effective.setStatuses(List.of(PaymentPlanStatusEnum.PENDING.getCode(), PaymentPlanStatusEnum.PARTIAL.getCode()));
        // dateEnd 取昨天：dateEnd 是闭区间，「昨天」即等价于「计划日期 < 今天」
        effective.setDateEnd(LocalDate.now().minusDays(1));
        // 用的是口径方法的返回值而不是原对象：helper 一旦改成返回收敛后的副本，
        // 这里忽略返回值就等于又把 scope 丢掉（单测 PaymentPlanApplicationServiceScopeTest 钉住这点）
        PaymentPlanQuery scoped = financeSupport.preparePaymentPlanQuery(effective);
        List<FeCrmPaymentPlan> rows = paymentPlanRepository.selectList(scoped);
        List<FeCrmPaymentPlan> limited = rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
        financeSupport.fillPaymentPlanAggregates(limited);
        return limited;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(PaymentPlanCmd cmd) {
        validateForCreate(cmd);
        FeCrmPaymentPlan plan = new FeCrmPaymentPlan();
        plan.setPlanNo(cmd.getPlanNo());
        plan.setCustomerId(cmd.getCustomerId());
        plan.setCustomerName(cmd.getCustomerName());
        plan.setOrderId(cmd.getOrderId());
        plan.setOrderNo(cmd.getOrderNo());
        plan.setPlanAmount(cmd.getPlanAmount());
        // 已回金额只能由回款审批累加，新建一律从 0 起算
        plan.setReceivedAmount(BigDecimal.ZERO);
        plan.setPlanDate(cmd.getPlanDate());
        plan.setStatus(PaymentPlanStatusEnum.PENDING.getCode());
        plan.setOwnerId(cmd.getOwnerId() != null ? cmd.getOwnerId() : FinanceUserSupport.currentUserId());
        plan.setOwnerName(StringUtils.isNotBlank(cmd.getOwnerName())
                ? cmd.getOwnerName() : FinanceUserSupport.currentUserName());
        plan.setRemark(cmd.getRemark());
        plan.setDelFlag("0");
        // 20261030-chenweihua（BP-11）：归属部门取所属订单的部门（与历史回填口径一致），
        // 期次 = 同订单内的下一个期次序号
        FeCrmOrder order = cmd.getOrderId() != null ? orderRepository.selectById(cmd.getOrderId()) : null;
        plan.setDeptId(order != null && order.getDeptId() != null
                ? order.getDeptId() : FinanceUserSupport.currentDeptId());
        plan.setPeriod(nextPeriod(cmd.getOrderId()));
        return paymentPlanRepository.insert(plan);
    }

    /**
     * 同订单内的下一个期次序号。
     *
     * <p>20261030-chenweihua（BP-11）：回款计划是「同一订单分几期还钱」，
     * 期次序号取已有计划里的最大值 + 1（一个计划都没有时从 1 起）。
     */
    private Integer nextPeriod(Long orderId) {
        if (orderId == null) {
            return null;
        }
        PaymentPlanQuery query = new PaymentPlanQuery();
        query.setOrderId(orderId);
        List<FeCrmPaymentPlan> plans = paymentPlanRepository.selectList(query);
        int max = 0;
        for (FeCrmPaymentPlan plan : plans) {
            if (plan.getPeriod() != null && plan.getPeriod() > max) {
                max = plan.getPeriod();
            }
        }
        return max + 1;
    }

    /**
     * 修改计划。
     * 20261026-chenweihua：已回金额与状态不采信前端传值 —— 它们只能由回款审批推进；
     * 另外计划金额不允许改到小于已回金额，否则计划会出现「已收 100、计划 50」的自相矛盾状态。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(PaymentPlanCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("回款计划 id 不能为空");
        }
        FeCrmPaymentPlan exist = requireExists(cmd.getId());
        if (cmd.getPlanAmount() != null) {
            BigDecimal received = exist.getReceivedAmount() == null ? BigDecimal.ZERO : exist.getReceivedAmount();
            if (cmd.getPlanAmount().compareTo(received) < 0) {
                throw new ServiceException("计划金额不能小于已回款金额");
            }
            exist.setPlanAmount(cmd.getPlanAmount());
        }
        if (StringUtils.isNotBlank(cmd.getPlanNo())) {
            exist.setPlanNo(cmd.getPlanNo());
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
        if (cmd.getPlanDate() != null) {
            exist.setPlanDate(cmd.getPlanDate());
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
        paymentPlanRepository.update(exist);
    }

    /**
     * 逻辑删除计划。
     * 20261026-chenweihua：已发生回款的计划不允许删除 —— 删掉它，
     * 财务就再也对不上「这个订单到底收回多少钱」，且没有任何痕迹可查。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmPaymentPlan exist = requireExists(id);
        BigDecimal received = exist.getReceivedAmount() == null ? BigDecimal.ZERO : exist.getReceivedAmount();
        if (received.compareTo(BigDecimal.ZERO) > 0) {
            throw new ServiceException("回款计划已有回款金额，不能删除");
        }
        paymentPlanRepository.deleteById(id);
    }

    /**
     * 存在性 + 数据范围校验：不存在抛业务异常，越权抛 403。
     *
     * <p>20261106-chenweihua（审计 B1/B5，CWE-639）：与其余四张财务单据同因同治 ——
     * 列表口径这次补上收敛后，按 id 的单条操作若不加守卫，就会留下
     * 「列表看不到、按 id 打接口能读能改」的缝；两边都由 {@link CrmScopeGuard}
     * 判定，才不会「列表点得进、详情 403」。回款计划无公海与协作人语义。
     */
    private FeCrmPaymentPlan requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("回款计划 id 不能为空");
        }
        FeCrmPaymentPlan exist = paymentPlanRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("回款计划不存在或已删除");
        }
        CrmScopeGuard.assertScope(exist, "回款计划",
                FeCrmPaymentPlan::getId,
                FeCrmPaymentPlan::getOwnerId,
                FeCrmPaymentPlan::getDeptId,
                null,
                null);
        return exist;
    }

    /** 新建校验：单号、客户、计划金额、计划日期必填 */
    private void validateForCreate(PaymentPlanCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("回款计划信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getPlanNo())) {
            throw new ServiceException("计划单号不能为空");
        }
        if (cmd.getCustomerId() == null) {
            throw new ServiceException("客户不能为空");
        }
        if (cmd.getPlanAmount() == null) {
            throw new ServiceException("计划金额不能为空");
        }
        if (cmd.getPlanAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("计划金额不能为负数");
        }
        if (cmd.getPlanDate() == null) {
            throw new ServiceException("计划回款日期不能为空");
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
