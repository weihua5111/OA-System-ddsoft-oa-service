package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceDailySummaryMapper;
import org.flowengine.crm.domain.query.CrmReportQuery;
import org.flowengine.crm.domain.report.CrmReportChart;
import org.flowengine.crm.domain.report.CrmReportColumn;
import org.flowengine.crm.domain.report.CrmReportData;
import org.flowengine.crm.domain.report.CrmReportSummary;
import org.flowengine.crm.domain.repository.CrmReportRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmApprovalMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmCallRecordMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmEmailTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmFollowupMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmInvoiceMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmLeadMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmOpportunityMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmOrderMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentPlanMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsRecordMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTargetMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkOrderMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkReportMapper;
import org.flowengine.crm.infrastructure.report.CrmReportCatalog;
import org.flowengine.crm.infrastructure.report.CrmReportColumnTitles;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ChartSeries;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Condition;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Derivation;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.MergeMode;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ReportField;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Segment;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryGroup;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.flowengine.crm.infrastructure.report.CrmReportSource;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 通用报表仓储实现。
 *
 * <p>：39 张报表走同一个端点，差异全部在
 * {@link CrmReportCatalog} 的定义里，这个类只写一遍取数引擎。
 *
 * <p><b>零 XML、零裸 SQL</b>：全部用条件构造器拼装，SQL 表达式只出现在定义表里；
 * 条件一律走参数占位（{@code {0}} 形式），不把请求参数拼进 SQL 字符串。
 *
 * <p><b>每个查询都带 LIMIT</b>：明细页走分页上限，分组查询走分组基数上限，
 * 内存合并的取数走明细上限 —— 聚合查询没有分页参数兜底，
 * 一旦某次误改了分组列，明细行会整片回到内存里。
 *
 * <p><b>别名一律带前缀</b>：分组值列用 {@code g_}、取值列用 {@code v_}、摘要列用 {@code s_}，
 * 避免别名与业务列同名时 PostgreSQL 在 ORDER BY / GROUP BY 里产生歧义。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class CrmReportRepositoryImpl implements CrmReportRepository {

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";

    /** 分组值列的别名前缀 */
    private static final String GROUP_ALIAS_PREFIX = "g_";

    /** 取值列的别名前缀 */
    private static final String VALUE_ALIAS_PREFIX = "v_";

    /** 摘要列的别名前缀 */
    private static final String SUMMARY_ALIAS_PREFIX = "s_";

    /** 默认页码 */
    private static final int DEFAULT_PAGE_NUM = 1;

    /** 默认每页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 每页条数上限 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 比率保留两位小数 */
    private static final int RATE_SCALE = 2;

    private final FeCrmApprovalMapper approvalMapper;
    private final AttendanceDailySummaryMapper attendanceMapper;
    private final FeCrmCallRecordMapper callRecordMapper;
    private final FeCrmCustomerMapper customerMapper;
    private final FeCrmEmailTaskMapper emailTaskMapper;
    private final FeCrmFollowupMapper followupMapper;
    private final FeCrmInvoiceMapper invoiceMapper;
    private final FeCrmLeadMapper leadMapper;
    private final FeCrmOpportunityMapper opportunityMapper;
    private final FeCrmOrderMapper orderMapper;
    private final FeCrmPaymentMapper paymentMapper;
    private final FeCrmPaymentPlanMapper paymentPlanMapper;
    private final FeCrmSmsRecordMapper smsRecordMapper;
    private final FeCrmSmsTaskMapper smsTaskMapper;
    private final FeCrmTargetMapper targetMapper;
    private final FeCrmTaskMapper taskMapper;
    private final FeCrmWorkOrderMapper workOrderMapper;
    private final FeCrmWorkReportMapper workReportMapper;

    @Override
    public CrmReportData selectReport(CrmReportQuery query) {
        CrmReportQuery effective = query == null ? new CrmReportQuery() : query;
        CrmReportDefinition definition = CrmReportCatalog.find(effective.getReport());
        if (definition == null) {
            throw new ServiceException("报表不存在：" + effective.getReport());
        }
        if (definition.getUnsupportedReason() != null) {
            throw new ServiceException(definition.getUnsupportedReason());
        }

        CrmReportData data = new CrmReportData();
        data.setColumns(buildColumns(definition));
        ReportRows reportRows = buildRows(definition, effective);
        applyDerivations(definition, reportRows.rows());
        data.setRows(reportRows.rows());
        data.setTotal(reportRows.total());
        data.setSummary(buildSummary(definition, effective));
        data.setChart(buildChart(definition, reportRows.rows()));
        return data;
    }

    /* ------------------------------------------------------------------ */
    /* 取数                                                                 */
    /* ------------------------------------------------------------------ */

    /** 取一整张报表的行 */
    private ReportRows buildRows(CrmReportDefinition definition, CrmReportQuery query) {
        List<Map<String, Object>> rows = switch (definition.getMergeMode()) {
            case NONE -> runSingle(definition, query);
            case BY_GROUP -> mergeByGroup(definition, query);
            case BY_CUSTOMER -> mergeByCustomer(definition, query);
            case PRODUCT -> mergeByProduct(definition, query);
        };
        sortRows(definition, rows);
        if (definition.getRowLimit() > 0 && rows.size() > definition.getRowLimit()) {
            rows = new ArrayList<>(rows.subList(0, definition.getRowLimit()));
        }
        long total = definition.isPaged() ? countRows(definition, query) : rows.size();
        return new ReportRows(rows, total);
    }

    /** 单段取数：分组查询一次取全量，明细查询走分页 */
    private List<Map<String, Object>> runSingle(CrmReportDefinition definition, CrmReportQuery query) {
        Segment segment = definition.getSegments().get(0);
        if (segment.getGroupExpression() != null) {
            return runSegment(segment, query, true, definition.getGroupLimit(), 0);
        }
        if (definition.isPaged()) {
            int pageSize = Math.min(Math.max(pageSizeOf(query), 1), MAX_PAGE_SIZE);
            int pageNum = Math.max(pageNumOf(query), 1);
            return runSegment(segment, query, false, pageSize, (pageNum - 1) * pageSize);
        }
        return runSegment(segment, query, false, segment.getLimit(), 0);
    }

    /**
     * 执行一个取数段。
     *
     * @param grouped 是否在 SQL 里分组
     * @param limit 行数上限
     * @param offset 起始偏移
     */
    private List<Map<String, Object>> runSegment(Segment segment, CrmReportQuery query, boolean grouped,
            int limit, int offset) {
        List<String> selectItems = new ArrayList<>();
        Map<String, String> aliasToKey = new LinkedHashMap<>();
        if (segment.getGroupExpression() != null && segment.getGroupKey() != null) {
            String alias = GROUP_ALIAS_PREFIX + snake(segment.getGroupKey());
            selectItems.add(segment.getGroupExpression() + " AS " + alias);
            aliasToKey.put(alias, segment.getGroupKey());
        }
        for (ReportField field : segment.getFields()) {
            String alias = VALUE_ALIAS_PREFIX + snake(field.getKey());
            selectItems.add(field.getExpression() + " AS " + alias);
            aliasToKey.put(alias, field.getKey());
        }
        for (ReportField field : segment.getHiddenFields()) {
            String alias = VALUE_ALIAS_PREFIX + snake(field.getKey());
            selectItems.add(field.getExpression() + " AS " + alias);
            aliasToKey.put(alias, field.getKey());
        }

        QueryWrapper<Object> wrapper = filtered(scopeOf(segment), segment.getConditions(), segment.getDateColumn(),
                segment.isTextDate(), query);
        wrapper.select(selectItems.toArray(new String[0]));
        if (grouped) {
            wrapper.groupBy(segment.getGroupByExpression() != null
                    ? segment.getGroupByExpression()
                    : segment.getGroupExpression());
            // 排序用输出别名：PostgreSQL 的 ORDER BY 先认输出列，
            // 分组表达式可能是 CASE 或关联子查询，直接排表达式在部分场景下会报歧义
            wrapper.orderByAsc(GROUP_ALIAS_PREFIX + snake(segment.getGroupKey()));
        }
        if (limit > 0) {
            wrapper.last("LIMIT " + limit + (offset > 0 ? " OFFSET " + offset : ""));
        }

        List<Map<String, Object>> raw = selectMaps(segment.getSource(), wrapper);
        List<Map<String, Object>> rows = new ArrayList<>(raw.size());
        for (Map<String, Object> item : raw) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : aliasToKey.entrySet()) {
                row.put(entry.getValue(), item.get(entry.getKey()));
            }
            rows.add(row);
        }
        return rows;
    }

    /** 明细报表的总条数 */
    private long countRows(CrmReportDefinition definition, CrmReportQuery query) {
        Segment segment = definition.getSegments().get(0);
        QueryWrapper<Object> wrapper = filtered(scopeOf(segment), segment.getConditions(), segment.getDateColumn(),
                segment.isTextDate(), query);
        wrapper.select("COUNT(1) AS cnt");
        wrapper.last("LIMIT 1");
        List<Map<String, Object>> raw = selectMaps(segment.getSource(), wrapper);
        if (raw.isEmpty()) {
            return 0L;
        }
        Long value = toLong(raw.get(0).get("cnt"));
        return value == null ? 0L : value;
    }

    /* ------------------------------------------------------------------ */
    /* 合并                                                                 */
    /* ------------------------------------------------------------------ */

    /** 按分组值合并：多张表各自按同一个维度分组，再把分组并成一行 */
    private List<Map<String, Object>> mergeByGroup(CrmReportDefinition definition, CrmReportQuery query) {
        String mergeKey = definition.getMergeKey();
        Map<String, Map<String, Object>> merged = new LinkedHashMap<>();
        for (Segment segment : definition.getSegments()) {
            List<Map<String, Object>> rows = runSegment(segment, query, true, definition.getGroupLimit(), 0);
            for (Map<String, Object> row : rows) {
                Object groupValue = row.get(mergeKey);
                Map<String, Object> target = merged.computeIfAbsent(String.valueOf(groupValue), key -> {
                    Map<String, Object> created = new LinkedHashMap<>();
                    created.put(mergeKey, groupValue);
                    return created;
                });
                mergeInto(target, row, mergeKey);
            }
        }
        return new ArrayList<>(merged.values());
    }

    /**
     * 按客户合并。
     *
     * <p>父段取客户明细（带维度值与客户 id），子段取回款明细（带客户 id 与金额），
     * 先把回款挂回客户，再按维度值合计。
     */
    private List<Map<String, Object>> mergeByCustomer(CrmReportDefinition definition, CrmReportQuery query) {
        List<Segment> segments = definition.getSegments();
        Segment parent = segments.get(0);
        String mergeKey = definition.getMergeKey();
        List<Map<String, Object>> parentRows = runSegment(parent, query, false, parent.getLimit(), 0);

        Map<String, Map<Long, BigDecimal>> childSums = new LinkedHashMap<>();
        for (int index = 1; index < segments.size(); index++) {
            Segment child = segments.get(index);
            String valueKey = child.getFields().get(0).getKey();
            Map<Long, BigDecimal> sums = new LinkedHashMap<>();
            List<Map<String, Object>> childRows = runSegment(child, query, false, child.getLimit(), 0);
            for (Map<String, Object> row : childRows) {
                Long customerId = toLong(row.get("customerId"));
                if (customerId == null) {
                    continue;
                }
                sums.merge(customerId, toDecimal(row.get(valueKey)), BigDecimal::add);
            }
            childSums.put(valueKey, sums);
        }

        Map<String, Map<String, Object>> groups = new LinkedHashMap<>();
        for (Map<String, Object> row : parentRows) {
            Object groupValue = row.get(mergeKey);
            Long customerId = toLong(row.get("customerId"));
            for (Map.Entry<String, Map<Long, BigDecimal>> entry : childSums.entrySet()) {
                BigDecimal value = customerId == null
                        ? BigDecimal.ZERO
                        : entry.getValue().getOrDefault(customerId, BigDecimal.ZERO);
                row.put(entry.getKey(), value);
            }
            Map<String, Object> target = groups.computeIfAbsent(String.valueOf(groupValue), key -> {
                Map<String, Object> created = new LinkedHashMap<>();
                created.put(mergeKey, groupValue);
                return created;
            });
            mergeInto(target, row, mergeKey);
            if (definition.getMergeCountKey() != null) {
                target.merge(definition.getMergeCountKey(), BigDecimal.ONE, CrmReportRepositoryImpl::sumValues);
            }
        }
        return new ArrayList<>(groups.values());
    }

    /**
     * 按产品合并。
     *
     * <p>订单的关联产品是 jsonb 数组，取数时已在 SQL 里摊平成「制表符分隔的字段」，
     * 这里按行按列拆开，再按产品或按时间分组。
     */
    private List<Map<String, Object>> mergeByProduct(CrmReportDefinition definition, CrmReportQuery query) {
        Segment segment = definition.getSegments().get(0);
        List<Map<String, Object>> rows = runSegment(segment, query, false, segment.getLimit(), 0);
        boolean byTime = definition.getProductTimeKey() != null;
        // 按分类合并时，摊平文本的最后一列是一级分类名称
        boolean byCategory = definition.getProductCategoryKey() != null;
        int minParts = byCategory ? 5 : 4;
        Map<String, Map<String, Object>> groups = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String text = asString(row.get("productsJson"));
            String month = asString(row.get("orderMonth"));
            for (String line : text.split("\n")) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split("\t", -1);
                if (parts.length < minParts) {
                    continue;
                }
                String key = byTime ? month : (byCategory ? parts[4] : parts[1]);
                Map<String, Object> target = groups.computeIfAbsent(key, ignored -> {
                    Map<String, Object> created = new LinkedHashMap<>();
                    if (byTime) {
                        created.put(definition.getProductTimeKey(), month);
                    } else if (byCategory) {
                        created.put(definition.getProductCategoryKey(), parts[4]);
                    } else {
                        created.put(definition.getProductNameKey(), parts[1]);
                        if (definition.getProductNoKey() != null) {
                            created.put(definition.getProductNoKey(), parts[0]);
                        }
                    }
                    return created;
                });
                target.merge(definition.getProductQtyKey(), toDecimal(parts[2]), CrmReportRepositoryImpl::sumValues);
                target.merge(definition.getProductAmountKey(), toDecimal(parts[3]), CrmReportRepositoryImpl::sumValues);
            }
        }
        return new ArrayList<>(groups.values());
    }

    /** 把一行的取值并进目标行（数值相加，文本保留先到的） */
    private void mergeInto(Map<String, Object> target, Map<String, Object> row, String mergeKey) {
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey().equals(mergeKey) || entry.getKey().equals("customerId")) {
                continue;
            }
            Object value = entry.getValue();
            if (value == null) {
                // HashMap.merge 在 value 为 null 时直接抛 NPE
                // （HashMap.java:1364），压根不会调用 remapping 函数 —— 而 sumValues 本身
                // 是能处理 null 的（文本保留先到的那个），所以问题出在 merge 的入参校验上。
                //
                // 实际踩中的场景：客户段的「所在部门」列是 MAX(dept_name)，
                // 该分组下客户的 dept_name 全为空时它就是 null ⇒
                // 「按创建人员汇总」「按负责人员汇总」两张报表直接 500「系统处理异常」，
                // 整页报表打不开（实测 report=group-create-by / group-owner）。
                //
                // null 的语义按 SQL 的 SUM 口径处理：不参与合并（等价于 SUM 忽略 NULL），
                // 但要在目标行补一个 null 占位，保证各行的列形状一致 ——
                // 前端是按 key 取值的，缺键与 null 值都渲染成「—」，但缺键会让列整体错位。
                target.putIfAbsent(entry.getKey(), null);
                continue;
            }
            target.merge(entry.getKey(), value, CrmReportRepositoryImpl::sumValues);
        }
    }

    /* ------------------------------------------------------------------ */
    /* 派生列 / 排序 / 摘要 / 图表                                           */
    /* ------------------------------------------------------------------ */

    /**
     * 计算派生列。
     *
     * <p>：占比、环比、名次、完成率都依赖多行之间的比较，
     * 放在 SQL 里要么写窗口函数要么写多段子查询，放在这里是几行代码 ——
     * 而且口径集中在一处，改口径只改这一处。
     */
    private void applyDerivations(CrmReportDefinition definition, List<Map<String, Object>> rows) {
        for (Derivation derivation : definition.getDerivations()) {
            switch (derivation.getKind()) {
                case SHARE_TOTAL -> applyShareTotal(derivation, rows);
                case RANK_DESC -> applyRank(derivation, rows);
                case GROWTH -> applyGrowth(derivation, rows);
                case RATIO -> applyRatio(derivation, rows, true);
                case AVERAGE -> applyRatio(derivation, rows, false);
                case MINUS -> applyMinus(derivation, rows);
                default -> {
                }
            }
        }
    }

    /** 占总量之比 */
    private void applyShareTotal(Derivation derivation, List<Map<String, Object>> rows) {
        BigDecimal total = BigDecimal.ZERO;
        for (Map<String, Object> row : rows) {
            total = total.add(toDecimal(row.get(derivation.getNumerator())));
        }
        for (Map<String, Object> row : rows) {
            row.put(derivation.getOutputKey(), ratio(toDecimal(row.get(derivation.getNumerator())), total));
        }
    }

    /** 降序名次 */
    private void applyRank(Derivation derivation, List<Map<String, Object>> rows) {
        List<Map<String, Object>> sorted = new ArrayList<>(rows);
        sorted.sort(Comparator.comparing(row -> toDecimal(row.get(derivation.getNumerator())),
                Comparator.reverseOrder()));
        int rank = 1;
        for (Map<String, Object> row : sorted) {
            row.put(derivation.getOutputKey(), BigDecimal.valueOf(rank));
            rank++;
        }
    }

    /** 与上一行的环比增长率 */
    private void applyGrowth(Derivation derivation, List<Map<String, Object>> rows) {
        BigDecimal previous = null;
        for (Map<String, Object> row : rows) {
            BigDecimal current = toDecimal(row.get(derivation.getNumerator()));
            if (previous == null || previous.compareTo(BigDecimal.ZERO) == 0) {
                row.put(derivation.getOutputKey(), BigDecimal.ZERO);
            } else {
                row.put(derivation.getOutputKey(), ratio(current.subtract(previous), previous));
            }
            previous = current;
        }
    }

    /** 两个列的比值 */
    private void applyRatio(Derivation derivation, List<Map<String, Object>> rows, boolean percent) {
        for (Map<String, Object> row : rows) {
            BigDecimal numerator = toDecimal(row.get(derivation.getNumerator()));
            BigDecimal denominator = toDecimal(row.get(derivation.getDenominator()));
            row.put(derivation.getOutputKey(),
                    percent ? ratio(numerator, denominator) : average(numerator, denominator));
        }
    }

    /** 两个列的差 */
    private void applyMinus(Derivation derivation, List<Map<String, Object>> rows) {
        for (Map<String, Object> row : rows) {
            BigDecimal numerator = toDecimal(row.get(derivation.getNumerator()));
            BigDecimal denominator = toDecimal(row.get(derivation.getDenominator()));
            row.put(derivation.getOutputKey(), numerator.subtract(denominator));
        }
    }

    /** 结果排序 */
    private void sortRows(CrmReportDefinition definition, List<Map<String, Object>> rows) {
        String orderKey = definition.getOrderKey();
        if (orderKey == null) {
            String mergeKey = definition.getMergeKey();
            if (mergeKey == null) {
                return;
            }
            rows.sort(Comparator.comparing(row -> asString(row.get(mergeKey)),
                    Comparator.nullsLast(Comparator.naturalOrder())));
            return;
        }
        if (definition.isOrderAsc()) {
            rows.sort(Comparator.comparing(row -> toDecimal(row.get(orderKey)),
                    Comparator.nullsLast(Comparator.naturalOrder())));
        } else {
            rows.sort(Comparator.comparing(row -> toDecimal(row.get(orderKey)),
                    Comparator.nullsLast(Comparator.reverseOrder())));
        }
    }

    /**
     * 取统计条。
     *
     * <p>直接聚合的项各跑一次标量查询（一张表一次），
     * 派生的项（未回款金额 = 订单总金额 − 已回款金额）在直接项取完之后再算。
     */
    private List<CrmReportSummary> buildSummary(CrmReportDefinition definition, CrmReportQuery query) {
        Map<String, BigDecimal> values = new LinkedHashMap<>();
        List<CrmReportSummary> summaries = new ArrayList<>();
        List<SummaryItem> derivedItems = new ArrayList<>();

        for (SummaryGroup group : definition.getSummaryGroups()) {
            List<String> selectItems = new ArrayList<>();
            Map<String, SummaryItem> itemByAlias = new LinkedHashMap<>();
            for (SummaryItem item : group.getItems()) {
                if (item.getOp() != null) {
                    derivedItems.add(item);
                    continue;
                }
                String alias = SUMMARY_ALIAS_PREFIX + snake(item.getAlias());
                selectItems.add(item.getExpression() + " AS " + alias);
                itemByAlias.put(alias, item);
            }
            if (selectItems.isEmpty()) {
                continue;
            }
            QueryWrapper<Object> wrapper = filtered(scopeOf(group), group.getConditions(), group.getDateColumn(),
                    group.isTextDate(), query);
            wrapper.select(selectItems.toArray(new String[0]));
            wrapper.last("LIMIT 1");
            List<Map<String, Object>> raw = selectMaps(group.getSource(), wrapper);
            if (raw.isEmpty()) {
                continue;
            }
            Map<String, Object> row = raw.get(0);
            for (Map.Entry<String, SummaryItem> entry : itemByAlias.entrySet()) {
                BigDecimal value = toDecimal(row.get(entry.getKey()));
                values.put(entry.getValue().getLabel(), value);
                summaries.add(new CrmReportSummary(entry.getValue().getLabel(), value,
                        entry.getValue().getUnit()));
            }
        }

        for (SummaryItem item : derivedItems) {
            BigDecimal value = computeSummary(item, values);
            values.put(item.getLabel(), value);
            summaries.add(new CrmReportSummary(item.getLabel(), value, item.getUnit()));
        }
        return summaries;
    }

    /** 计算派生的统计项 */
    private BigDecimal computeSummary(SummaryItem item, Map<String, BigDecimal> values) {
        List<BigDecimal> operands = new ArrayList<>();
        for (String label : item.getOperands()) {
            operands.add(values.getOrDefault(label, BigDecimal.ZERO));
        }
        BigDecimal first = operands.isEmpty() ? BigDecimal.ZERO : operands.get(0);
        BigDecimal second = operands.size() < 2 ? BigDecimal.ZERO : operands.get(1);
        return switch (item.getOp()) {
            case MINUS -> first.subtract(second);
            case PLUS -> first.add(second);
            case RATIO100 -> ratio(first, second);
            case AVERAGE -> average(first, second);
        };
    }

    /** 生成图表系列 */
    private List<CrmReportChart> buildChart(CrmReportDefinition definition, List<Map<String, Object>> rows) {
        List<CrmReportChart> charts = new ArrayList<>();
        for (ChartSeries series : definition.getChartSeries()) {
            List<String> labels = new ArrayList<>(rows.size());
            List<BigDecimal> values = new ArrayList<>(rows.size());
            for (Map<String, Object> row : rows) {
                labels.add(asString(row.get(series.getCategoryKey())));
                values.add(toDecimal(row.get(series.getValueKeys().get(0))));
            }
            charts.add(new CrmReportChart(series.getName(), labels, values));
        }
        return charts;
    }

    /** 列定义：文案与顺序取自前端定义表（生成产物） */
    private List<CrmReportColumn> buildColumns(CrmReportDefinition definition) {
        List<CrmReportColumn> columns = new ArrayList<>();
        for (String[] item : CrmReportColumnTitles.columns(definition.getKey())) {
            CrmReportColumn column = new CrmReportColumn();
            column.setKey(item[0]);
            column.setTitle(item[1]);
            column.setNumeric(Boolean.parseBoolean(item[2]));
            columns.add(column);
        }
        return columns;
    }

    /* ------------------------------------------------------------------ */
    /* 查询条件                                                             */
    /* ------------------------------------------------------------------ */

    /**
     * 按筛选条件拼查询构造器（不带 select 项）。
     *
     * <p>：条件一律走参数占位，请求参数不拼进 SQL 字符串。
     */
    private QueryWrapper<Object> filtered(Scope scope, List<Condition> conditions, String dateColumn,
            boolean textDate, CrmReportQuery query) {
        QueryWrapper<Object> wrapper = new QueryWrapper<>();
        wrapper.eq("del_flag", NOT_DELETED);
        for (Condition condition : conditions) {
            wrapper.apply(condition.getSql(), condition.getValues().toArray());
        }
        if (query.getOwnerId() != null && scope.ownerColumn() != null) {
            wrapper.eq(scope.ownerColumn(), query.getOwnerId());
        }
        if (query.getDeptId() != null && scope.deptColumn() != null) {
            wrapper.eq(scope.deptColumn(), query.getDeptId());
        }
        if (query.getStatus() != null && scope.statusColumn() != null) {
            wrapper.eq(scope.statusColumn(), query.getStatus());
        }
        if (query.getSource() != null && scope.sourceColumn() != null) {
            wrapper.eq(scope.sourceColumn(), query.getSource());
        }
        if (query.getStage() != null && scope.stageColumn() != null) {
            wrapper.eq(scope.stageColumn(), query.getStage());
        }
        applyDateRange(wrapper, dateColumn, textDate, query);
        return wrapper;
    }

    /**
     * 时间窗口。
     *
     * <p>给了起止日期就用起止日期；只给年份就用那一整年；
     * 年份与月份都给就用那一个月。
     * 上界补到当天 23:59:59 —— 只补日期的话，当天零点之后的数据会被漏掉。
     *
     * <p>文本日期列（yyyy-MM-dd 的 varchar，如考勤日汇总的 check_date）按日期字符串绑定：
     * 字典序与时间序一致（同 CheckInRecordRepositoryImpl 对 check_in_date 的口径），
     * 上界即当天、无需补 23:59:59；绑 LocalDateTime 会让 varchar 与 timestamp 比较直接报错。
     */
    private void applyDateRange(QueryWrapper<Object> wrapper, String dateColumn, boolean textDate,
            CrmReportQuery query) {
        if (dateColumn == null) {
            return;
        }
        LocalDate start = query.getDateStart();
        LocalDate end = query.getDateEnd();
        Integer year = query.getYear();
        Integer month = query.getMonth();
        if (start == null && end == null && year != null) {
            start = LocalDate.of(year, 1, 1);
            end = LocalDate.of(year, 12, 31);
            if (month != null && month >= 1 && month <= 12) {
                start = LocalDate.of(year, month, 1);
                end = start.with(TemporalAdjusters.lastDayOfMonth());
            }
        }
        if (start != null) {
            wrapper.ge(dateColumn, textDate ? start.toString() : start.atStartOfDay());
        }
        if (end != null) {
            wrapper.le(dateColumn, textDate ? end.toString() : end.atTime(23, 59, 59));
        }
    }

    /* ------------------------------------------------------------------ */
    /* 取数源与取值转换                                                     */
    /* ------------------------------------------------------------------ */

    /** 取数源对应的持久化接口 */
    private BaseMapper<?> mapperOf(CrmReportSource source) {
        return switch (source) {
            case APPROVAL -> approvalMapper;
            case ATTENDANCE -> attendanceMapper;
            case CALL_RECORD -> callRecordMapper;
            case CUSTOMER -> customerMapper;
            case EMAIL_TASK -> emailTaskMapper;
            case FOLLOWUP -> followupMapper;
            case INVOICE -> invoiceMapper;
            case LEAD -> leadMapper;
            case OPPORTUNITY -> opportunityMapper;
            case ORDER -> orderMapper;
            case PAYMENT -> paymentMapper;
            case PAYMENT_PLAN -> paymentPlanMapper;
            case SMS_RECORD -> smsRecordMapper;
            case SMS_TASK -> smsTaskMapper;
            case TARGET -> targetMapper;
            case TASK -> taskMapper;
            case WORK_ORDER -> workOrderMapper;
            case WORK_REPORT -> workReportMapper;
            default -> throw new ServiceException("暂不支持的报表取数源：" + source);
        };
    }

    /**
     * 执行查询并取回行。
     *
     * <p>这里把 Mapper 擦成原始类型：各表的实体类型不同，
     * 而查询是按字符串拼出来的、跟实体类型无关，
     * 泛型只在这一层挡路，擦掉它换来一张表不用写一遍查询代码。
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<Map<String, Object>> selectMaps(CrmReportSource source, QueryWrapper<Object> wrapper) {
        BaseMapper mapper = mapperOf(source);
        return mapper.selectMaps(wrapper);
    }

    /** 取数段的筛选列 */
    private Scope scopeOf(Segment segment) {
        return new Scope(segment.getOwnerColumn(), segment.getDeptColumn(), segment.getStatusColumn(),
                segment.getSourceColumn(), segment.getStageColumn());
    }

    /** 摘要组的筛选列 */
    private Scope scopeOf(SummaryGroup group) {
        return new Scope(group.getOwnerColumn(), group.getDeptColumn(), group.getStatusColumn(),
                group.getSourceColumn(), group.getStageColumn());
    }

    /** 数值相加；文本保留先到的那个 */
    private static Object sumValues(Object left, Object right) {
        if (left instanceof Number first && right instanceof Number second) {
            return toDecimal(first).add(toDecimal(second));
        }
        return left == null ? right : left;
    }

    /** 数值相加（计数合并用） */
    private static BigDecimal addDecimals(BigDecimal left, BigDecimal right) {
        return left.add(right);
    }

    /** 取数值；取不到按 0 算（空值参与求和不应该让整列变成空） */
    private static BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        if (value instanceof String text) {
            try {
                return new BigDecimal(text.trim());
            } catch (NumberFormatException e) {
                return BigDecimal.ZERO;
            }
        }
        return BigDecimal.ZERO;
    }

    /** 取长整型 */
    private static Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 取文本 */
    private static String asString(Object value) {
        if (value == null) {
            return "";
        }
        return String.valueOf(value);
    }

    /** 比率（分母为 0 时取 0） */
    private static BigDecimal ratio(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(RATE_SCALE, RoundingMode.HALF_UP);
        }
        return part.multiply(BigDecimal.valueOf(100)).divide(total, RATE_SCALE, RoundingMode.HALF_UP);
    }

    /** 均值（分母为 0 时取 0） */
    private static BigDecimal average(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(RATE_SCALE, RoundingMode.HALF_UP);
        }
        return part.divide(total, RATE_SCALE, RoundingMode.HALF_UP);
    }

    /** 驼峰转下划线（SQL 别名用） */
    private static String snake(String key) {
        StringBuilder builder = new StringBuilder(key.length() + 4);
        for (int index = 0; index < key.length(); index++) {
            char current = key.charAt(index);
            if (Character.isUpperCase(current)) {
                if (index > 0) {
                    builder.append('_');
                }
                builder.append(Character.toLowerCase(current));
            } else {
                builder.append(current);
            }
        }
        return builder.toString();
    }

    /** 页码 */
    private static int pageNumOf(CrmReportQuery query) {
        Integer pageNum = query.getPageNum();
        return pageNum == null ? DEFAULT_PAGE_NUM : pageNum;
    }

    /** 每页条数 */
    private static int pageSizeOf(CrmReportQuery query) {
        Integer pageSize = query.getPageSize();
        return pageSize == null ? DEFAULT_PAGE_SIZE : pageSize;
    }

    /**
     * 筛选列。
     *
     * @param ownerColumn 归属人列
     * @param deptColumn 归属部门列
     * @param statusColumn 状态列
     * @param sourceColumn 来源列
     * @param stageColumn 阶段列
     */
    private record Scope(String ownerColumn, String deptColumn, String statusColumn, String sourceColumn,
            String stageColumn) {
    }

    /**
     * 报表行与总条数。
     *
     * @param rows 行数据
     * @param total 总条数
     */
    private record ReportRows(List<Map<String, Object>> rows, long total) {
    }
}
