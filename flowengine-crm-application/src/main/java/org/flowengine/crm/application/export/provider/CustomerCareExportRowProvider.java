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
        return customerCareRepository.selectPage(pageNum, pageSize, query);
    }
}