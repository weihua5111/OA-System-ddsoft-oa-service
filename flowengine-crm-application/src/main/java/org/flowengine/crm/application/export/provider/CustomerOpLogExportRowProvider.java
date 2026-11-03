package org.flowengine.crm.application.export.provider;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.query.BizChangeLogQuery;
import org.flowengine.crm.domain.repository.FeCrmBizChangeLogRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.springframework.stereotype.Component;

/**
 * 客户操作日志导出取数（BP-10）。
 *
 * <p>20261103-chenweihua：原型《客户详情》的「操作日志」页签有导出按钮。
 * 导出器按**模块**选行源 —— 此前这里挂的是 customer 模块，
 * 导出来的是客户而不是操作日志，列 key（changeType / oldValue…）在客户实体上不存在，
 * 导出文件会是一堆空列。所以单开一个模块「customerOpLog」。
 *
 * <p>行源是 fe_crm_biz_change_log 里 biz_type='customer' 的那些行 ——
 * 与「操作日志」页签查的是同一批数据，导出范围与页面所见一致。
 */
@Component("crmCustomerOpLogExportRowProvider")
public class CustomerOpLogExportRowProvider extends AbstractCrmExportRowProvider<BizChangeLogQuery> {

    /** 业务对象类型：客户 */
    private static final String BIZ_TYPE = "customer";

    /** 垃圾客户池标记：1 在垃圾池里（共享池，对所有人可见） */
    private static final String TRASH_FLAG_ON = "1";

    private final FeCrmBizChangeLogRepository changeLogRepository;

    private final FeCrmCustomerRepository customerRepository;

    public CustomerOpLogExportRowProvider(FeCrmBizChangeLogRepository changeLogRepository,
                                          FeCrmCustomerRepository customerRepository) {
        super("customerOpLog", BizChangeLogQuery.class);
        this.changeLogRepository = changeLogRepository;
        this.customerRepository = customerRepository;
    }

    @Override
    protected PageResult<?> loadPage(BizChangeLogQuery query, int pageNum, int pageSize) {
        // 本模块只导客户域的流水：biz_type 强制覆盖，不接受前端传别的业务域
        query.setBizType(BIZ_TYPE);
        if (query.getBizId() != null) {
            assertCustomerVisible(query.getBizId());
        }
        return changeLogRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 校验当前导出发起人有权导出该客户的操作日志。
     *
     * <p>20261103-chenweihua：导出在后台线程里跑，没有登录态 ——
     * 但任务创建时已把发起人身份捕获进 {@code CrmLoginContext}，
     * 守卫会从那里读，口径与页面上看到的一致。
     */
    private void assertCustomerVisible(Long customerId) {
        FeCrmCustomer customer = customerRepository.selectById(customerId);
        if (customer == null) {
            throw new ServiceException("客户不存在或已删除");
        }
        // 垃圾客户池是共享池，与公海一样对所有人可见（口径同客户应用服务）
        if (TRASH_FLAG_ON.equals(customer.getIsTrash())) {
            return;
        }
        CrmScopeGuard.assertScope(customer, "客户",
                FeCrmCustomer::getId,
                FeCrmCustomer::getOwnerId,
                FeCrmCustomer::getDeptId,
                FeCrmCustomer::getIsPublic,
                FeCrmCustomer::getTeam);
    }
}
