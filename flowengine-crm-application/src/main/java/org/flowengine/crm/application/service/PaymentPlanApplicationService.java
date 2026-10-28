package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.domain.enums.PaymentPlanStatusEnum;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.flowengine.crm.domain.repository.FeCrmPaymentPlanRepository;
import org.flowengine.crm.application.cmd.PaymentPlanCmd;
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
 * <p><b>数据权限口径</b>：回款计划是公司级的收款计划表（契约 §2.2「部门/公司级不过滤」），
 * 因此列表不做「只看自己」收敛；它带 owner_id 只是为了标记责任人。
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

    /** 分页条数上限，超出会拖垮查询 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 默认分页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    public PageResult<FeCrmPaymentPlan> page(int pageNum, int pageSize, PaymentPlanQuery query) {
        return paymentPlanRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize), query);
    }

    public List<FeCrmPaymentPlan> list(PaymentPlanQuery query) {
        List<FeCrmPaymentPlan> rows = paymentPlanRepository.selectList(query);
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    public FeCrmPaymentPlan detail(Long id) {
        return requireExists(id);
    }

    /**
     * 逾期计划清单。
     * 20261026-chenweihua：逾期 = 计划日期已过 且 状态仍是待回款/部分回款。
     * 口径落在「日期 + 状态」两个条件上而不是给计划打一个 overdue 标记：
     * 标记需要定时任务每天扫一遍才准，而日期是客观事实，永远不会过期。
     */
    public List<FeCrmPaymentPlan> overdue() {
        PaymentPlanQuery query = new PaymentPlanQuery();
        query.setStatuses(List.of(PaymentPlanStatusEnum.PENDING.getCode(), PaymentPlanStatusEnum.PARTIAL.getCode()));
        // dateEnd 取昨天：dateEnd 是闭区间，「昨天」即等价于「计划日期 < 今天」
        query.setDateEnd(LocalDate.now().minusDays(1));
        List<FeCrmPaymentPlan> rows = paymentPlanRepository.selectList(query);
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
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
        return paymentPlanRepository.insert(plan);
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

    /** 存在性校验：不存在抛业务异常 */
    private FeCrmPaymentPlan requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("回款计划 id 不能为空");
        }
        FeCrmPaymentPlan exist = paymentPlanRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("回款计划不存在或已删除");
        }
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
