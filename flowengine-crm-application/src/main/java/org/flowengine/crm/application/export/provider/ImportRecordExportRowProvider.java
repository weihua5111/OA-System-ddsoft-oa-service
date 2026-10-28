package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.service.ImportRecordApplicationService;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.ImportRecordQuery;
import org.springframework.stereotype.Component;

/**
 * 导入记录模块的全量导出取数。
 *
 * <p>20261026-chenweihua：走 ImportRecordApplicationService.page 而不是直接查仓储 ——
 * 应用服务的 page 里已经做了数据权限收敛与分页上限，
 * 导出必须与用户在列表页看到的数据一致，直接查仓储会绕过归属收敛把别人的数据导出去。
 */
@Component("crmImportRecordExportRowProvider")
public class ImportRecordExportRowProvider extends AbstractCrmExportRowProvider<ImportRecordQuery> {

    private final ImportRecordApplicationService applicationService;

    public ImportRecordExportRowProvider(ImportRecordApplicationService applicationService) {
        super("import-record", ImportRecordQuery.class);
        this.applicationService = applicationService;
    }

    @Override
    protected PageResult<?> loadPage(ImportRecordQuery query, int pageNum, int pageSize) {
        return applicationService.page(pageNum, pageSize, query);
    }
}
