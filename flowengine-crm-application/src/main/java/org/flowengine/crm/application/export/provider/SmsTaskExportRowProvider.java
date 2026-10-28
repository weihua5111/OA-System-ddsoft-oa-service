package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.SmsTaskQuery;
import org.flowengine.crm.domain.repository.FeCrmSmsTaskRepository;
import org.springframework.stereotype.Component;

/**
 * 短信群发导出取数。
 *
 * <p>20261026-chenweihua：走短信群发仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 SmsTaskQuery；导出的范围必须与短信群发列表页看到的完全一致。
 */
@Component("crmSmsTaskExportRowProvider")
public class SmsTaskExportRowProvider extends AbstractCrmExportRowProvider<SmsTaskQuery> {

    private final FeCrmSmsTaskRepository smsTaskRepository;

    public SmsTaskExportRowProvider(FeCrmSmsTaskRepository smsTaskRepository) {
        super("sms-task", SmsTaskQuery.class);
        this.smsTaskRepository = smsTaskRepository;
    }

    @Override
    protected PageResult<?> loadPage(SmsTaskQuery query, int pageNum, int pageSize) {
        return smsTaskRepository.selectPage(pageNum, pageSize, query);
    }
}