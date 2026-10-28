package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.EmailTaskQuery;
import org.flowengine.crm.domain.repository.FeCrmEmailTaskRepository;
import org.springframework.stereotype.Component;

/**
 * 邮件群发导出取数。
 *
 * <p>20261026-chenweihua：走邮件群发仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 EmailTaskQuery；导出的范围必须与邮件群发列表页看到的完全一致。
 */
@Component("crmEmailTaskExportRowProvider")
public class EmailTaskExportRowProvider extends AbstractCrmExportRowProvider<EmailTaskQuery> {

    private final FeCrmEmailTaskRepository emailTaskRepository;

    public EmailTaskExportRowProvider(FeCrmEmailTaskRepository emailTaskRepository) {
        super("email-task", EmailTaskQuery.class);
        this.emailTaskRepository = emailTaskRepository;
    }

    @Override
    protected PageResult<?> loadPage(EmailTaskQuery query, int pageNum, int pageSize) {
        return emailTaskRepository.selectPage(pageNum, pageSize, query);
    }
}