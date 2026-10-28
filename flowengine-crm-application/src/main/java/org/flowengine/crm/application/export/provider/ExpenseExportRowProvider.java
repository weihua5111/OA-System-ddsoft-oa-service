package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.ExpenseQuery;
import org.flowengine.crm.domain.repository.FeCrmExpenseRepository;
import org.springframework.stereotype.Component;

/**
 * 费用导出取数。
 *
 * <p>20261026-chenweihua：走费用仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 ExpenseQuery；导出的范围必须与费用列表页看到的完全一致。
 */
@Component("crmExpenseExportRowProvider")
public class ExpenseExportRowProvider extends AbstractCrmExportRowProvider<ExpenseQuery> {

    private final FeCrmExpenseRepository expenseRepository;

    public ExpenseExportRowProvider(FeCrmExpenseRepository expenseRepository) {
        super("expense", ExpenseQuery.class);
        this.expenseRepository = expenseRepository;
    }

    @Override
    protected PageResult<?> loadPage(ExpenseQuery query, int pageNum, int pageSize) {
        return expenseRepository.selectPage(pageNum, pageSize, query);
    }
}