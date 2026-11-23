package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.InvoiceCmd;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.application.support.FinanceUserSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmInvoice;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.enums.InvoiceStatusEnum;
import org.flowengine.crm.domain.enums.InvoiceTypeEnum;
import org.flowengine.crm.domain.query.InvoiceQuery;
import org.flowengine.crm.domain.repository.FeCrmInvoiceRepository;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 发票应用服务。
 * 20261026-chenweihua：发票不参与审批流，只有「开具」与「作废」两态（契约 §3.7），
 * 所以这里没有 submit/approve，只有唯一的写动作 void。
 *
 * <p><b>数据权限口径</b>：发票是 owner 类资源（契约 §2.2），列表默认收敛到当前登录人。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmInvoiceApplicationService")
@RequiredArgsConstructor
public class InvoiceApplicationService {

    private final FeCrmInvoiceRepository invoiceRepository;

    /**
     * 订单仓储（BP-11）。
     * 20261030-chenweihua：发票的「订单归属人」「归属部门」都取自订单。
     */
    private final FeCrmOrderRepository orderRepository;

    /**
     * 财务聚合列回填（BP-11）。
     * 20261030-chenweihua：订单归属人不在发票表里，按本页 order_id 一次性取回。
     */
    private final CrmFinanceSupport financeSupport;

    private static final int MAX_PAGE_SIZE = 200;

    private static final int DEFAULT_PAGE_SIZE = 10;

    public PageResult<FeCrmInvoice> page(int pageNum, int pageSize, InvoiceQuery query) {
        InvoiceQuery effective = prepareQuery(query);
        PageResult<FeCrmInvoice> result = invoiceRepository.selectPage(normalizePageNum(pageNum),
                normalizePageSize(pageSize), effective);
        financeSupport.fillInvoiceAggregates(result.getRows());
        return result;
    }

    public List<FeCrmInvoice> list(InvoiceQuery query) {
        InvoiceQuery effective = prepareQuery(query);
        List<FeCrmInvoice> rows = invoiceRepository.selectList(effective);
        List<FeCrmInvoice> limited = rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
        financeSupport.fillInvoiceAggregates(limited);
        return limited;
    }

    public FeCrmInvoice detail(Long id) {
        FeCrmInvoice exist = requireExists(id);
        financeSupport.fillInvoiceAggregates(List.of(exist));
        return exist;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(InvoiceCmd cmd) {
        validateForCreate(cmd);
        FeCrmInvoice invoice = new FeCrmInvoice();
        invoice.setInvoiceNo(cmd.getInvoiceNo());
        invoice.setInvoiceCode(cmd.getInvoiceCode());
        invoice.setCustomerId(cmd.getCustomerId());
        invoice.setCustomerName(cmd.getCustomerName());
        invoice.setOrderId(cmd.getOrderId());
        invoice.setOrderNo(cmd.getOrderNo());
        invoice.setAmount(cmd.getAmount());
        invoice.setTaxAmount(cmd.getTaxAmount() == null ? BigDecimal.ZERO : cmd.getTaxAmount());
        invoice.setInvoiceType(StringUtils.isNotBlank(cmd.getInvoiceType())
                ? cmd.getInvoiceType() : InvoiceTypeEnum.SPECIAL.getCode());
        invoice.setInvoiceDate(cmd.getInvoiceDate());
        invoice.setStatus(InvoiceStatusEnum.ISSUED.getCode());
        invoice.setOwnerId(cmd.getOwnerId() != null ? cmd.getOwnerId() : FinanceUserSupport.currentUserId());
        invoice.setOwnerName(StringUtils.isNotBlank(cmd.getOwnerName())
                ? cmd.getOwnerName() : FinanceUserSupport.currentUserName());
        invoice.setRemark(cmd.getRemark());
        invoice.setRemarkInfo(cmd.getRemarkInfo());
        invoice.setDelFlag("0");
        // 20261030-chenweihua（BP-11）：归属部门与订单归属人取自所属订单（与历史回填口径一致）
        FeCrmOrder order = cmd.getOrderId() != null ? orderRepository.selectById(cmd.getOrderId()) : null;
        invoice.setDeptId(order != null && order.getDeptId() != null
                ? order.getDeptId() : FinanceUserSupport.currentDeptId());
        invoice.setOrderOwnerId(order == null ? null : order.getOwnerId());
        return invoiceRepository.insert(invoice);
    }

    /**
     * 修改发票。
     * 20261026-chenweihua：已作废的发票不允许再改 ——
     * 作废是终态，允许继续编辑会让「作废票」重新变成有金额的有效票，统计口径失真。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(InvoiceCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("发票 id 不能为空");
        }
        FeCrmInvoice exist = requireExists(cmd.getId());
        if (InvoiceStatusEnum.VOIDED.getCode().equals(exist.getStatus())) {
            throw new ServiceException("已作废的发票不允许修改");
        }
        if (StringUtils.isNotBlank(cmd.getInvoiceNo())) {
            exist.setInvoiceNo(cmd.getInvoiceNo());
        }
        if (cmd.getInvoiceCode() != null) {
            exist.setInvoiceCode(cmd.getInvoiceCode());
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
        if (cmd.getTaxAmount() != null) {
            exist.setTaxAmount(cmd.getTaxAmount());
        }
        if (StringUtils.isNotBlank(cmd.getInvoiceType())) {
            exist.setInvoiceType(cmd.getInvoiceType());
        }
        if (cmd.getInvoiceDate() != null) {
            exist.setInvoiceDate(cmd.getInvoiceDate());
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
        // 20261123-chenweihua：备注信息是列表里的独立列（与「票据内容」remark 并列），允许清空
        if (cmd.getRemarkInfo() != null) {
            exist.setRemarkInfo(cmd.getRemarkInfo());
        }
        invoiceRepository.update(exist);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmInvoice exist = requireExists(id);
        if (!InvoiceStatusEnum.ISSUED.getCode().equals(exist.getStatus())) {
            throw new ServiceException("已作废的发票不允许删除");
        }
        invoiceRepository.deleteById(id);
    }

    /**
     * 作废发票。
     * 20261026-chenweihua：作废是状态流转而不是删除 ——
     * 发票一旦开出就必须在账上留痕（税务要求），删除会让「开过票」这件事彻底消失。
     */
    @Transactional(rollbackFor = Exception.class)
    public void voidInvoice(Long id) {
        FeCrmInvoice exist = requireExists(id);
        if (InvoiceStatusEnum.VOIDED.getCode().equals(exist.getStatus())) {
            throw new ServiceException("发票已作废，不能重复作废");
        }
        exist.setStatus(InvoiceStatusEnum.VOIDED.getCode());
        invoiceRepository.update(exist);
    }

    /**
     * 存在性 + 数据范围校验：不存在抛业务异常，越权抛 403。
     *
     * <p>20261106-chenweihua（审计 B1，CWE-639）：列表按数据范围收敛，但 detail / update /
     * remove / submit 全走这个 {@code selectById}，任何登录用户按 id 都能读改别人的发票。
     * 守卫加在唯一入口上，口径与列表同为 {@link CrmScopeGuard}；发票无公海/协作人语义。
     */
    private FeCrmInvoice requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("发票 id 不能为空");
        }
        FeCrmInvoice exist = invoiceRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("发票不存在或已删除");
        }
        CrmScopeGuard.assertScope(exist, "发票",
                FeCrmInvoice::getId,
                FeCrmInvoice::getOwnerId,
                FeCrmInvoice::getDeptId,
                null,
                null);
        return exist;
    }

    /** 新建校验：发票号、金额、开票日期必填，金额必须为正 */
    private void validateForCreate(InvoiceCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("发票信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getInvoiceNo())) {
            throw new ServiceException("发票号码不能为空");
        }
        if (cmd.getAmount() == null) {
            throw new ServiceException("发票金额不能为空");
        }
        if (cmd.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("发票金额必须大于 0");
        }
        if (cmd.getInvoiceDate() == null) {
            throw new ServiceException("开票日期不能为空");
        }
        if (StringUtils.isNotBlank(cmd.getInvoiceType())
                && InvoiceTypeEnum.ofCode(cmd.getInvoiceType()) == null) {
            throw new ServiceException("发票类型取值非法：" + cmd.getInvoiceType());
        }
    }

    /**
     * 列表查询前的准备：数据权限收敛。
     *
     * <p>20261030-chenweihua（BP-11）：口径收在 {@link CrmFinanceSupport}，
     * 应用服务与导出取数共用同一份。
     */
    private InvoiceQuery prepareQuery(InvoiceQuery query) {
        return financeSupport.prepareInvoiceQuery(query);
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
