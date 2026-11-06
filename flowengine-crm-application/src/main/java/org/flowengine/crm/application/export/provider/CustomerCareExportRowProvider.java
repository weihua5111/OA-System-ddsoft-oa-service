package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.CustomerCareQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerCareRepository;
import org.springframework.stereotype.Component;

/**
 * 客户关怀导出取数。
 *
 * <p>20261026-chenweihua：走客户关怀仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 CustomerCareQuery；导出的范围必须与客户关怀列表页看到的完全一致。
 */
@Component("crmCustomerCareExportRowProvider")
public class CustomerCareExportRowProvider extends AbstractCrmExportRowProvider<CustomerCareQuery> {

    private final FeCrmCustomerCareRepository customerCareRepository;

    public CustomerCareExportRowProvider(FeCrmCustomerCareRepository customerCareRepository) {
        super("customer-care", CustomerCareQuery.class);
        this.customerCareRepository = customerCareRepository;
    }

    @Override
    protected PageResult<?> loadPage(CustomerCareQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return customerCareRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261106-chenweihua：口径与客户关怀应用服务一致 ——
     * 导出的范围必须与列表页看到的相同，否则页面上看不到的提醒会被导出文件带出去。
     * 异步取数线程的身份由 CrmLoginContext 带过来，解析器会优先读它。
     */
    private void applyOwnerScope(CustomerCareQuery query) {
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