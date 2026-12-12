package org.flowengine.crm.infrastructure.report;

import java.util.ArrayList;
import java.util.List;

/**
 * 一张通用报表的定义。
 *
 * <p>：报表域有 39 张报表页，全部走同一个端点
 * （{@code GET /crm/stat/report}）。差别只在「取哪张表、怎么分组、统计什么、怎么合并」，
 * 所以这里把差异声明成数据，引擎只写一遍 ——
 * 逐张报表写一个查询方法会得到 39 段几乎一样的取数代码，
 * 改一次口径（比如「成交额只算已通过审批的订单」）要改 39 处。
 *
 * <p><b>为什么定义放在基础设施层</b>：定义里带 SQL 表达式（取数项、分组表达式），
 * 那是持久化细节，不该出现在领域层。
 * 领域层只保留 {@code CrmReportData}（结果形状）与 {@code CrmReportRepository}（端口）。
 *
 * <p><b>与前端定义表的关系</b>：列的 key / title、统计条的 label 必须与前端
 * {@code src/views/crms/stat/report/registry.ts} 逐字一致 ——
 * 前端表格按 key 取值渲染、统计条按 label 取值，对不上就是整列空白或统计条空着。
 * 两边的一致性由 {@code D:\dev\.work\check-report-contract.mjs} 静态核对。
 */
public final class CrmReportDefinition {

    /** 报表 key（与前端定义表的 key 一致） */
    private final String key;

    /** 报表名称（用于日志与错误信息） */
    private final String title;

    /** 取数段 */
    private final List<Segment> segments = new ArrayList<>();

    /** 合并方式 */
    private MergeMode mergeMode = MergeMode.NONE;

    /** 合并键（MERGE_BY_GROUP / MERGE_BY_CUSTOMER 时有效） */
    private String mergeKey;

    /**
     * 合并时按「条数」而不是「求和」统计的列。
     *
     * <p>：维度分布报表的「新增客户」是客户条数，
     * 而同一行里的「跟进次数」「成交次数」「成交总额」是求和 ——
     * 两种口径混在一张表里，所以显式声明哪一列走计数。
     */
    private String mergeCountKey;

    /** 按产品合并时的产品名列 */
    private String productNameKey;

    /** 按产品合并时的产品编号列 */
    private String productNoKey;

    /** 按产品合并时的时间列 */
    private String productTimeKey;

    /** 按产品合并时的数量列 */
    private String productQtyKey;

    /** 按产品合并时的金额列 */
    private String productAmountKey;

    /**
     * 按产品分类合并时的分类名列。
     *
     * <p>：产品主数据与产品分类树建好之后，
     * 《按分类汇总》不再需要报「未实现」。分类取一级分类 ——
     * 产品挂在分类树的第三级，按最细的分类汇总会退化成「一行一个产品」，
     * 那不是汇总，是把《按产品汇总》换个名字。
     */
    private String productCategoryKey;

    /** 派生列（在行数据上二次计算的列） */
    private final List<Derivation> derivations = new ArrayList<>();

    /** 摘要取数组 */
    private final List<SummaryGroup> summaryGroups = new ArrayList<>();

    /** 图表系列 */
    private final List<ChartSeries> chartSeries = new ArrayList<>();

    /** 是否分页（明细报表分页；分组报表一次取全量分组后内存分页） */
    private boolean paged;

    /** 分组结果的行数上限（分组基数不可预知时的硬顶） */
    private int groupLimit = 500;

    /**
     * 结果行数上限。
     *
     * <p>：《客户成交top10》这类报表天生只要前 N 名，
     * 不设上限的话会把全部客户都算出来再丢掉 —— 那是白做的功。
     */
    private int rowLimit;

    /**
     * 结果排序列（输出列的 key）。
     *
     * <p>：多段合并之后各段自己的排序就失效了
     * （《客户成交top10》是按成交总额排的，不是按客户名排的），
     * 所以合并完要按结果列重排一次。
     */
    private String orderKey;

    /** 排序方向 */
    private boolean orderAsc = true;

    /**
     * 尚未实现的原因。
     *
     * <p>：有的报表依赖还没有的主数据（比如产品分类），
     * 这类报表返回明确错误而不是空数据 ——
     * 返回空数组会被前端当成「这张报表没有数据」，
     * 把「报表没实现」伪装成「业务没数据」，这个错误会一直藏着没人发现。
     */
    private String unsupportedReason;

    private CrmReportDefinition(String key, String title) {
        this.key = key;
        this.title = title;
    }

    /** 新建一张报表定义 */
    public static CrmReportDefinition of(String key, String title) {
        return new CrmReportDefinition(key, title);
    }

    /** 标记为尚未实现（取数时会抛明确错误） */
    public CrmReportDefinition unsupported(String reason) {
        this.unsupportedReason = reason;
        return this;
    }

    public String getUnsupportedReason() {
        return unsupportedReason;
    }

    /** 加一个取数段 */
    public CrmReportDefinition segment(Segment segment) {
        segments.add(segment);
        return this;
    }

    /** 设合并方式 */
    public CrmReportDefinition merge(MergeMode mode, String mergeKey) {
        this.mergeMode = mode;
        this.mergeKey = mergeKey;
        return this;
    }

    /** 设合并时按条数统计的列 */
    public CrmReportDefinition mergeCount(String key) {
        this.mergeCountKey = key;
        return this;
    }

    /**
     * 设按产品合并的输出列。
     *
     * @param nameKey 产品名列（按产品分组时用）
     * @param noKey 产品编号列（按产品分组时用）
     * @param timeKey 时间列（按时间分组时用）
     * @param qtyKey 数量列
     * @param amountKey 金额列
     */
    public CrmReportDefinition product(String nameKey, String noKey, String timeKey, String qtyKey,
            String amountKey) {
        this.mergeMode = MergeMode.PRODUCT;
        this.productNameKey = nameKey;
        this.productNoKey = noKey;
        this.productTimeKey = timeKey;
        this.productQtyKey = qtyKey;
        this.productAmountKey = amountKey;
        return this;
    }

    /**
     * 设按产品分类合并的输出列。
     *
     * <p>：《按分类汇总》—
     * 订单的关联产品摊平后按「产品所属的一级分类」分组，
     * 数量与金额按分类求和。
     *
     * @param categoryKey 分类名列（一级分类名称）
     * @param qtyKey      数量列
     * @param amountKey   金额列
     */
    public CrmReportDefinition productCategory(String categoryKey, String qtyKey, String amountKey) {
        this.mergeMode = MergeMode.PRODUCT;
        this.productCategoryKey = categoryKey;
        this.productNameKey = null;
        this.productNoKey = null;
        this.productTimeKey = null;
        this.productQtyKey = qtyKey;
        this.productAmountKey = amountKey;
        return this;
    }

    /** 加派生列 */
    public CrmReportDefinition derive(Derivation derivation) {
        derivations.add(derivation);
        return this;
    }

    /** 加摘要取数组 */
    public CrmReportDefinition summary(SummaryGroup group) {
        summaryGroups.add(group);
        return this;
    }

    /** 加图表系列 */
    public CrmReportDefinition chart(ChartSeries series) {
        chartSeries.add(series);
        return this;
    }

    /** 设是否分页 */
    public CrmReportDefinition paged(boolean value) {
        this.paged = value;
        return this;
    }

    /** 设分组行数上限 */
    public CrmReportDefinition groupLimit(int value) {
        this.groupLimit = value;
        return this;
    }

    /** 设结果行数上限（0 = 不限） */
    public CrmReportDefinition rowLimit(int value) {
        this.rowLimit = value;
        return this;
    }

    /** 设结果排序列与方向 */
    public CrmReportDefinition orderBy(String key, boolean asc) {
        this.orderKey = key;
        this.orderAsc = asc;
        return this;
    }

    public int getRowLimit() {
        return rowLimit;
    }

    public String getOrderKey() {
        return orderKey;
    }

    public boolean isOrderAsc() {
        return orderAsc;
    }

    public String getKey() {
        return key;
    }

    public String getTitle() {
        return title;
    }

    public List<Segment> getSegments() {
        return segments;
    }

    public MergeMode getMergeMode() {
        return mergeMode;
    }

    public String getMergeKey() {
        return mergeKey;
    }

    public String getMergeCountKey() {
        return mergeCountKey;
    }

    public String getProductNameKey() {
        return productNameKey;
    }

    public String getProductNoKey() {
        return productNoKey;
    }

    public String getProductTimeKey() {
        return productTimeKey;
    }

    public String getProductQtyKey() {
        return productQtyKey;
    }

    public String getProductAmountKey() {
        return productAmountKey;
    }

    public String getProductCategoryKey() {
        return productCategoryKey;
    }

    public List<Derivation> getDerivations() {
        return derivations;
    }

    public List<SummaryGroup> getSummaryGroups() {
        return summaryGroups;
    }

    public List<ChartSeries> getChartSeries() {
        return chartSeries;
    }

    public boolean isPaged() {
        return paged;
    }

    public int getGroupLimit() {
        return groupLimit;
    }

    /* ------------------------------------------------------------------ */
    /* 内部类型                                                             */
    /* ------------------------------------------------------------------ */

    /**
     * 合并方式。
     */
    public enum MergeMode {
        /** 单段取数，不合并 */
        NONE,
        /** 按分组值合并（多张表的计数并到同一分组上） */
        BY_GROUP,
        /**
         * 按客户合并。
         * 维度分布类报表的回款总额来自回款单表，
         * 回款单上只有 customer_id 没有城市 / 行业，
         * 所以先按客户取回两组明细，在内存里按客户映射到分组再合计。
         */
        BY_CUSTOMER,
        /**
         * 按产品合并。
         * 订单的关联产品存在 jsonb 数组里，
         * 一个订单有多个产品时一行会被拆成多行，
         * 所以先把 jsonb 摊平再按产品或按时间分组。
         */
        PRODUCT
    }

    /**
     * 一个取数段。
     */
    public static final class Segment {

        /** 取数源 */
        private final CrmReportSource source;

        /** 分组表达式（空 = 不分组） */
        private String groupExpression;

        /**
         * GROUP BY 表达式（空 = 与分组表达式相同）。
         *
         * <p>：分组值是关联子查询时，
         * PostgreSQL 不允许把「引用了外层列的子查询」直接放进 GROUP BY ——
         * 它会报「subquery uses ungrouped column」。
         * 所以这里允许「按原始列分组、把子查询只放在 SELECT 里」：
         * 子查询引用的那一列本身就是分组列，合法。
         */
        private String groupByExpression;

        /** 分组值的输出 key（空 = 不输出分组值） */
        private String groupKey;

        /** 输出列 */
        private final List<ReportField> fields = new ArrayList<>();

        /** 隐藏列（只用于合并，不出现在结果里） */
        private final List<ReportField> hiddenFields = new ArrayList<>();

        /** 时间过滤列 */
        private String dateColumn;

        /**
         * 时间过滤列是否 yyyy-MM-dd 文本日期列。
         *
         * <p>考勤日汇总的 check_date 是 varchar 日期，
         * 不能绑 LocalDateTime（varchar 与 timestamp 无法直接比较）——
         * 文本日期按日期字符串绑定，字典序与时间序一致
         * （同 CheckInRecordRepositoryImpl 对 check_in_date 的口径）。
         */
        private boolean textDate;

        /** 固定条件 */
        private final List<Condition> conditions = new ArrayList<>();

        /** 归属人列（默认 owner_id） */
        private String ownerColumn = "owner_id";

        /** 归属部门列（默认 dept_id） */
        private String deptColumn = "dept_id";

        /** 状态列（筛选入参 status 落到这一列，空 = 不支持状态筛选） */
        private String statusColumn;

        /** 来源列（筛选入参 source 落到这一列，空 = 不支持来源筛选） */
        private String sourceColumn;

        /** 阶段列（筛选入参 stage 落到这一列，空 = 不支持阶段筛选） */
        private String stageColumn;

        /** 排序表达式（空 = 不排序） */
        private String orderBy;

        /** 排序方向 */
        private boolean orderAsc;

        /** 取数行数上限（明细段不分页时生效） */
        private int limit = 2000;

        public Segment(CrmReportSource source) {
            this.source = source;
        }

        public Segment group(String expression, String key) {
            this.groupExpression = expression;
            this.groupKey = key;
            return this;
        }

        /** 单独指定 GROUP BY 表达式 */
        public Segment groupBy(String expression) {
            this.groupByExpression = expression;
            return this;
        }

        public Segment field(ReportField field) {
            fields.add(field);
            return this;
        }

        public Segment hidden(ReportField field) {
            hiddenFields.add(field);
            return this;
        }

        public Segment dateColumn(String value) {
            this.dateColumn = value;
            return this;
        }

        /** 时间过滤列（yyyy-MM-dd 文本日期列，按日期字符串比较） */
        public Segment textDateColumn(String value) {
            this.dateColumn = value;
            this.textDate = true;
            return this;
        }

        public Segment condition(Condition condition) {
            conditions.add(condition);
            return this;
        }

        public Segment ownerColumn(String value) {
            this.ownerColumn = value;
            return this;
        }

        public Segment deptColumn(String value) {
            this.deptColumn = value;
            return this;
        }

        public Segment statusColumn(String value) {
            this.statusColumn = value;
            return this;
        }

        public Segment sourceColumn(String value) {
            this.sourceColumn = value;
            return this;
        }

        public Segment stageColumn(String value) {
            this.stageColumn = value;
            return this;
        }

        public Segment orderBy(String expression, boolean asc) {
            this.orderBy = expression;
            this.orderAsc = asc;
            return this;
        }

        public Segment limit(int value) {
            this.limit = value;
            return this;
        }

        public CrmReportSource getSource() {
            return source;
        }

        public String getGroupExpression() {
            return groupExpression;
        }

        public String getGroupByExpression() {
            return groupByExpression;
        }

        public String getGroupKey() {
            return groupKey;
        }

        public List<ReportField> getFields() {
            return fields;
        }

        public List<ReportField> getHiddenFields() {
            return hiddenFields;
        }

        public String getDateColumn() {
            return dateColumn;
        }

        public boolean isTextDate() {
            return textDate;
        }

        public List<Condition> getConditions() {
            return conditions;
        }

        public String getOwnerColumn() {
            return ownerColumn;
        }

        public String getDeptColumn() {
            return deptColumn;
        }

        public String getStatusColumn() {
            return statusColumn;
        }

        public String getSourceColumn() {
            return sourceColumn;
        }

        public String getStageColumn() {
            return stageColumn;
        }

        public String getOrderBy() {
            return orderBy;
        }

        public boolean isOrderAsc() {
            return orderAsc;
        }

        public int getLimit() {
            return limit;
        }
    }

    /**
     * 一个输出列。
     */
    public static final class ReportField {

        /** 输出 key（驼峰） */
        private final String key;

        /** SQL 表达式 */
        private final String expression;

        /** 是否数值列 */
        private final boolean numeric;

        public ReportField(String key, String expression, boolean numeric) {
            this.key = key;
            this.expression = expression;
            this.numeric = numeric;
        }

        /** 文本列 */
        public static ReportField text(String key, String expression) {
            return new ReportField(key, expression, false);
        }

        /** 数值列 */
        public static ReportField num(String key, String expression) {
            return new ReportField(key, expression, true);
        }

        public String getKey() {
            return key;
        }

        public String getExpression() {
            return expression;
        }

        public boolean isNumeric() {
            return numeric;
        }
    }

    /**
     * 一个固定条件。
     *
     * <p>取值走参数占位（{@code {0}} 形式），不拼进 SQL 字符串。
     */
    public static final class Condition {

        /** SQL 片段，占位符用 {0} {1} */
        private final String sql;

        /** 绑定参数 */
        private final List<Object> values = new ArrayList<>();

        public Condition(String sql, Object... values) {
            this.sql = sql;
            this.values.addAll(List.of(values));
        }

        /** 等值条件 */
        public static Condition eq(String column, Object value) {
            return new Condition(column + " = {0}", value);
        }

        public String getSql() {
            return sql;
        }

        public List<Object> getValues() {
            return values;
        }
    }

    /**
     * 派生列的算法。
     */
    public enum DerivationKind {
        /** 占位与总量之比（×100） */
        SHARE_TOTAL,
        /** 按数值列降序的名次 */
        RANK_DESC,
        /** 与上一行的环比增长率（×100） */
        GROWTH,
        /** 两个列的比值（×100） */
        RATIO,
        /** 两个列的比值（不乘 100） */
        AVERAGE,
        /** 两个列的差 */
        MINUS
    }

    /**
     * 一个派生列。
     */
    public static final class Derivation {

        /** 派生算法 */
        private final DerivationKind kind;

        /** 输出 key */
        private final String outputKey;

        /** 分子列（RATIO / AVERAGE） */
        private final String numerator;

        /** 分母列（RATIO / AVERAGE） */
        private final String denominator;

        private Derivation(DerivationKind kind, String outputKey, String numerator, String denominator) {
            this.kind = kind;
            this.outputKey = outputKey;
            this.numerator = numerator;
            this.denominator = denominator;
        }

        /** 占总量之比 */
        public static Derivation shareTotal(String outputKey, String column) {
            return new Derivation(DerivationKind.SHARE_TOTAL, outputKey, column, null);
        }

        /** 降序名次 */
        public static Derivation rankDesc(String outputKey, String column) {
            return new Derivation(DerivationKind.RANK_DESC, outputKey, column, null);
        }

        /** 环比增长率 */
        public static Derivation growth(String outputKey, String column) {
            return new Derivation(DerivationKind.GROWTH, outputKey, column, null);
        }

        /** 比值（百分数） */
        public static Derivation ratio(String outputKey, String numerator, String denominator) {
            return new Derivation(DerivationKind.RATIO, outputKey, numerator, denominator);
        }

        /** 均值（不乘 100） */
        public static Derivation average(String outputKey, String numerator, String denominator) {
            return new Derivation(DerivationKind.AVERAGE, outputKey, numerator, denominator);
        }

        /** 差值 */
        public static Derivation minus(String outputKey, String numerator, String denominator) {
            return new Derivation(DerivationKind.MINUS, outputKey, numerator, denominator);
        }

        public DerivationKind getKind() {
            return kind;
        }

        public String getOutputKey() {
            return outputKey;
        }

        public String getNumerator() {
            return numerator;
        }

        public String getDenominator() {
            return denominator;
        }
    }

    /**
     * 一个摘要取数组：一张表上的一组标量聚合。
     */
    public static final class SummaryGroup {

        /** 取数源 */
        private final CrmReportSource source;

        /** 摘要项 */
        private final List<SummaryItem> items = new ArrayList<>();

        /** 时间过滤列 */
        private String dateColumn;

        /** 时间过滤列是否 yyyy-MM-dd 文本日期列（口径同 {@link Segment#textDateColumn(String)}） */
        private boolean textDate;

        /** 固定条件 */
        private final List<Condition> conditions = new ArrayList<>();

        /** 归属人列 */
        private String ownerColumn = "owner_id";

        /** 归属部门列 */
        private String deptColumn = "dept_id";

        /** 状态列 */
        private String statusColumn;

        /** 来源列 */
        private String sourceColumn;

        /** 阶段列 */
        private String stageColumn;

        public SummaryGroup(CrmReportSource source) {
            this.source = source;
        }

        public SummaryGroup item(SummaryItem item) {
            items.add(item);
            return this;
        }

        public SummaryGroup dateColumn(String value) {
            this.dateColumn = value;
            return this;
        }

        /** 时间过滤列（yyyy-MM-dd 文本日期列，按日期字符串比较） */
        public SummaryGroup textDateColumn(String value) {
            this.dateColumn = value;
            this.textDate = true;
            return this;
        }

        public SummaryGroup condition(Condition condition) {
            conditions.add(condition);
            return this;
        }

        public SummaryGroup ownerColumn(String value) {
            this.ownerColumn = value;
            return this;
        }

        public SummaryGroup deptColumn(String value) {
            this.deptColumn = value;
            return this;
        }

        public SummaryGroup statusColumn(String value) {
            this.statusColumn = value;
            return this;
        }

        public SummaryGroup sourceColumn(String value) {
            this.sourceColumn = value;
            return this;
        }

        public SummaryGroup stageColumn(String value) {
            this.stageColumn = value;
            return this;
        }

        public CrmReportSource getSource() {
            return source;
        }

        public List<SummaryItem> getItems() {
            return items;
        }

        public String getDateColumn() {
            return dateColumn;
        }

        public boolean isTextDate() {
            return textDate;
        }

        public List<Condition> getConditions() {
            return conditions;
        }

        public String getOwnerColumn() {
            return ownerColumn;
        }

        public String getDeptColumn() {
            return deptColumn;
        }

        public String getStatusColumn() {
            return statusColumn;
        }

        public String getSourceColumn() {
            return sourceColumn;
        }

        public String getStageColumn() {
            return stageColumn;
        }
    }

    /**
     * 摘要项的派生算法。
     *
     * <p>：有些统计项不是一个聚合表达式能算出来的
     * （「未回款金额」= 订单总金额 − 已回款金额，两个数来自两张表），
     * 所以摘要项分两种：直接聚合的（expression 非空）与由其它摘要项算出来的（op 非空）。
     */
    public enum SummaryOp {
        /** 减 */
        MINUS,
        /** 加 */
        PLUS,
        /** 比值（×100） */
        RATIO100,
        /** 均值（不乘 100） */
        AVERAGE
    }

    /**
     * 一个摘要项：一张表上的一个标量聚合，或由其它摘要项派生出来的值。
     */
    public static final class SummaryItem {

        /** 取数别名（ASCII，用于读查询结果） */
        private final String alias;

        /** 统计项名称（与前端定义表的 label 逐字一致） */
        private final String label;

        /** SQL 聚合表达式（直接聚合时非空） */
        private final String expression;

        /** 单位 */
        private final String unit;

        /** 派生算法（派生项非空） */
        private final SummaryOp op;

        /** 参与运算的其它摘要项 label（派生项非空） */
        private final List<String> operands = new ArrayList<>();

        private SummaryItem(String alias, String label, String expression, String unit) {
            this.alias = alias;
            this.label = label;
            this.expression = expression;
            this.unit = unit;
            this.op = null;
        }

        private SummaryItem(String alias, String label, String unit, SummaryOp op, String... operandLabels) {
            this.alias = alias;
            this.label = label;
            this.expression = null;
            this.unit = unit;
            this.op = op;
            this.operands.addAll(List.of(operandLabels));
        }

        /** 直接聚合的摘要项 */
        public static SummaryItem of(String alias, String label, String expression, String unit) {
            return new SummaryItem(alias, label, expression, unit);
        }

        /** 由其它摘要项派生出来的摘要项 */
        public static SummaryItem derived(String alias, String label, String unit, SummaryOp op,
                String... operandLabels) {
            return new SummaryItem(alias, label, unit, op, operandLabels);
        }

        public String getAlias() {
            return alias;
        }

        public String getLabel() {
            return label;
        }

        public String getExpression() {
            return expression;
        }

        public String getUnit() {
            return unit;
        }

        public SummaryOp getOp() {
            return op;
        }

        public List<String> getOperands() {
            return operands;
        }
    }

    /**
     * 一个图表系列。
     */
    public static final class ChartSeries {

        /** 系列名 */
        private final String name;

        /** 分类轴取值列 */
        private final String categoryKey;

        /** 数值列 */
        private final List<String> valueKeys = new ArrayList<>();

        public ChartSeries(String name, String categoryKey, String... keys) {
            this.name = name;
            this.categoryKey = categoryKey;
            this.valueKeys.addAll(List.of(keys));
        }

        public String getName() {
            return name;
        }

        public String getCategoryKey() {
            return categoryKey;
        }

        public List<String> getValueKeys() {
            return valueKeys;
        }
    }
}
