package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.ExpenseQuery;
import org.flowengine.crm.domain.repository.FeCrmExpenseRepository;
import org.springframework.stereotype.Component;

/**
 * 费用导出取数。
 *
 * <p>20261026-chenweihua：走费用仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 ExpenseQuery；导出的范围必须与费用列表页看到的完全一致。
 *
 * <p>20261030-chenweihua（BP-11）：数据权限口径交给 {@link CrmFinanceSupport}，
 * 与列表页共用同一份实现 —— 否则「页面上是 6 行、导出里是全量」这类分叉极难定位。
 */
@Component("crmExpenseExportRowProvider")
public class ExpenseExportRowProvider extends AbstractCrmExportRowProvider<ExpenseQuery> {

    private final FeCrmExpenseRepository expenseRepository;

    private final CrmFinanceSupport financeSupport;

    public ExpenseExportRowProvider(FeCrmExpenseRepository expenseRepository, CrmFinanceSupport financeSupport) {
        super("expense", ExpenseQuery.class);
        this.expenseRepository = expenseRepository;
        this.financeSupport = financeSupport;
    }

    @Override
    protected PageResult<?> loadPage(ExpenseQuery query, int pageNum, int pageSize) {
        ExpenseQuery effective = financeSupport.prepareExpenseQuery(query);
        return expenseRepository.selectPage(pageNum, pageSize, effective);
    }
}
