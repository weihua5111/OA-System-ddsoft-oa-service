package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.ContactQuery;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.springframework.stereotype.Component;

/**
 * 联系人导出取数。
 *
 * <p>20261026-chenweihua：走联系人仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 ContactQuery；导出的范围必须与联系人列表页看到的完全一致。
 */
@Component("crmContactExportRowProvider")
public class ContactExportRowProvider extends AbstractCrmExportRowProvider<ContactQuery> {

    private final FeCrmContactRepository contactRepository;

    public ContactExportRowProvider(FeCrmContactRepository contactRepository) {
        super("contact", ContactQuery.class);
        this.contactRepository = contactRepository;
    }

    @Override
    protected PageResult<?> loadPage(ContactQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return contactRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径与 联系人应用服务一致 ——
     * 导出的范围必须与列表页看到的相同，否则用户导出来的就是页面上看不到的数据。
     */
    private void applyOwnerScope(ContactQuery query) {
        CrmDataScopeResolver.resolve(
                query.getScope(),
                query::getOwnerId,
                query::setOwnerId,
                query::getDeptId,
                query::setDeptId,
                null,
                null,
                true,
                true,
                query.getCustomerId() != null);
    }
}
