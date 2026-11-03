package org.flowengine.crm.application.export.provider;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.query.CustomerOwnershipQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerOwnershipRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.springframework.stereotype.Component;

/**
 * 客户归属记录导出取数（BP-10）。
 *
 * <p>20261103-chenweihua：原型《客户详情》的「归属记录」页签有导出按钮。
 * 导出器按**模块**选行源 —— 此前这里挂的是 customer 模块，
 * 导出来的是**客户**而不是归属流水，列 key（ownerName / previousOwnerName…）
 * 在客户实体上根本不存在，导出文件会是一堆空列。
 * 所以单开一个模块「customerOwnership」，行源是 fe_crm_customer_ownership。
 *
 * <p>导出的范围必须与页面上看到的完全一致：页面上能看的客户，导出才导得出来。
 */
@Component("crmCustomerOwnershipExportRowProvider")
public class CustomerOwnershipExportRowProvider extends AbstractCrmExportRowProvider<CustomerOwnershipQuery> {

    /** 垃圾客户池标记：1 在垃圾池里（共享池，对所有人可见） */
    private static final String TRASH_FLAG_ON = "1";

    private final FeCrmCustomerOwnershipRepository ownershipRepository;

    private final FeCrmCustomerRepository customerRepository;

    public CustomerOwnershipExportRowProvider(FeCrmCustomerOwnershipRepository ownershipRepository,
                                             FeCrmCustomerRepository customerRepository) {
        super("customerOwnership", CustomerOwnershipQuery.class);
        this.ownershipRepository = ownershipRepository;
        this.customerRepository = customerRepository;
    }

    @Override
    protected PageResult<?> loadPage(CustomerOwnershipQuery query, int pageNum, int pageSize) {
        if (query.getCustomerId() != null) {
            assertCustomerVisible(query.getCustomerId());
        }
        return ownershipRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 校验当前导出发起人有权导出该客户的归属记录。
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
