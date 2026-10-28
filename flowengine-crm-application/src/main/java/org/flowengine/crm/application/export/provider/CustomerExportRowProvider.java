package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.CustomerQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.springframework.stereotype.Component;

/**
 * 客户导出取数。
 *
 * <p>20261026-chenweihua：走客户仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 CustomerQuery；导出的范围必须与客户列表页看到的完全一致。
 */
@Component("crmCustomerExportRowProvider")
public class CustomerExportRowProvider extends AbstractCrmExportRowProvider<CustomerQuery> {

    private final FeCrmCustomerRepository customerRepository;

    public CustomerExportRowProvider(FeCrmCustomerRepository customerRepository) {
        super("customer", CustomerQuery.class);
        this.customerRepository = customerRepository;
    }

    @Override
    protected PageResult<?> loadPage(CustomerQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return customerRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径与 客户应用服务一致 ——
     * 导出的范围必须与列表页看到的相同，否则用户导出来的就是页面上看不到的数据。
     */
    private void applyOwnerScope(CustomerQuery query) {
        CrmDataScopeResolver.resolve(
                query.getScope(),
                query::getOwnerId,
                query::setOwnerId,
                query::getDeptId,
                query::setDeptId,
                query::getIsPublic,
                query::setIsPublic,
                true,
                true);
    }
}
