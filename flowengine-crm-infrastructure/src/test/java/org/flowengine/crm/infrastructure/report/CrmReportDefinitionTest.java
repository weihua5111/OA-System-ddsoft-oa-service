package org.flowengine.crm.infrastructure.report;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ChartSeries;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Condition;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Derivation;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.DerivationKind;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.MergeMode;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ReportField;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Segment;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryGroup;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryOp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmReportDefinition} 定义模型的行为锁定：
 * 默认值、流式装配、product/productCategory 的置空语义、条件占位、派生/摘要工厂。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CrmReportDefinition 定义模型行为锁定")
class CrmReportDefinitionTest {

    @Test
    @DisplayName("新建定义的默认值：NONE 合并、groupLimit 500、rowLimit 0、升序、不分页、无未实现原因")
    void 定义默认值() {
        CrmReportDefinition def = CrmReportDefinition.of("k", "标题");
        assertThat(def.getKey()).isEqualTo("k");
        assertThat(def.getTitle()).isEqualTo("标题");
        assertThat(def.getMergeMode()).isEqualTo(MergeMode.NONE);
        assertThat(def.getMergeKey()).isNull();
        assertThat(def.getMergeCountKey()).isNull();
        assertThat(def.isPaged()).isFalse();
        assertThat(def.getGroupLimit()).isEqualTo(500);
        assertThat(def.getRowLimit()).isZero();
        assertThat(def.getOrderKey()).isNull();
        assertThat(def.isOrderAsc()).isTrue();
        assertThat(def.getUnsupportedReason()).isNull();
        assertThat(def.getSegments()).isEmpty();
        assertThat(def.getDerivations()).isEmpty();
        assertThat(def.getSummaryGroups()).isEmpty();
        assertThat(def.getChartSeries()).isEmpty();
    }

    @Test
    @DisplayName("取数段默认值：owner_id/dept_id 归属列、limit 2000、不排序、无分组/状态/来源/阶段列")
    void 取数段默认值() {
        Segment segment = new Segment(CrmReportSource.ORDER);
        assertThat(segment.getSource()).isEqualTo(CrmReportSource.ORDER);
        assertThat(segment.getOwnerColumn()).isEqualTo("owner_id");
        assertThat(segment.getDeptColumn()).isEqualTo("dept_id");
        assertThat(segment.getLimit()).isEqualTo(2000);
        assertThat(segment.isOrderAsc()).isFalse();
        assertThat(segment.getGroupExpression()).isNull();
        assertThat(segment.getGroupByExpression()).isNull();
        assertThat(segment.getGroupKey()).isNull();
        assertThat(segment.getDateColumn()).isNull();
        assertThat(segment.isTextDate()).isFalse();
        assertThat(segment.getStatusColumn()).isNull();
        assertThat(segment.getSourceColumn()).isNull();
        assertThat(segment.getStageColumn()).isNull();
        assertThat(segment.getOrderBy()).isNull();
        assertThat(segment.getFields()).isEmpty();
        assertThat(segment.getHiddenFields()).isEmpty();
        assertThat(segment.getConditions()).isEmpty();
    }

    @Test
    @DisplayName("流式装配：segment/merge/mergeCount/derive/summary/chart/paged/groupLimit/rowLimit/orderBy 返回自身并生效")
    void 流式装配() {
        Segment segment = CrmReportSpec.seg(CrmReportSource.CUSTOMER);
        Derivation derivation = Derivation.shareTotal("newRatio", "newCustomer");
        SummaryGroup group = new SummaryGroup(CrmReportSource.CUSTOMER);
        ChartSeries series = new ChartSeries("系列", "time", "amount");
        CrmReportDefinition def = CrmReportDefinition.of("k", "标题")
                .segment(segment)
                .merge(MergeMode.BY_CUSTOMER, "name")
                .mergeCount("newCustomer")
                .derive(derivation)
                .summary(group)
                .chart(series)
                .paged(true)
                .groupLimit(100)
                .rowLimit(10)
                .orderBy("dealAmount", false)
                .unsupported("缺主数据");
        assertThat(def.getSegments()).containsExactly(segment);
        assertThat(def.getMergeMode()).isEqualTo(MergeMode.BY_CUSTOMER);
        assertThat(def.getMergeKey()).isEqualTo("name");
        assertThat(def.getMergeCountKey()).isEqualTo("newCustomer");
        assertThat(def.getDerivations()).containsExactly(derivation);
        assertThat(def.getSummaryGroups()).containsExactly(group);
        assertThat(def.getChartSeries()).containsExactly(series);
        assertThat(def.isPaged()).isTrue();
        assertThat(def.getGroupLimit()).isEqualTo(100);
        assertThat(def.getRowLimit()).isEqualTo(10);
        assertThat(def.getOrderKey()).isEqualTo("dealAmount");
        assertThat(def.isOrderAsc()).isFalse();
        assertThat(def.getUnsupportedReason()).isEqualTo("缺主数据");
    }

    @Test
    @DisplayName("product()：切 PRODUCT 合并并设五个输出列；productCategory()：置空 name/no/time 三列")
    void 产品合并两种形态() {
        CrmReportDefinition byProduct = CrmReportDefinition.of("k", "t")
                .product("name", "productNo", null, "qty", "amount");
        assertThat(byProduct.getMergeMode()).isEqualTo(MergeMode.PRODUCT);
        assertThat(byProduct.getProductNameKey()).isEqualTo("name");
        assertThat(byProduct.getProductNoKey()).isEqualTo("productNo");
        assertThat(byProduct.getProductTimeKey()).isNull();
        assertThat(byProduct.getProductQtyKey()).isEqualTo("qty");
        assertThat(byProduct.getProductAmountKey()).isEqualTo("amount");
        assertThat(byProduct.getProductCategoryKey()).isNull();

        CrmReportDefinition byCategory = CrmReportDefinition.of("k", "t")
                .product("name", "productNo", "time", "qty", "amount")
                .productCategory("name", "qty", "amount");
        assertThat(byCategory.getMergeMode()).isEqualTo(MergeMode.PRODUCT);
        assertThat(byCategory.getProductCategoryKey()).isEqualTo("name");
        assertThat(byCategory.getProductNameKey()).isNull();
        assertThat(byCategory.getProductNoKey()).isNull();
        assertThat(byCategory.getProductTimeKey()).isNull();
        assertThat(byCategory.getProductQtyKey()).isEqualTo("qty");
        assertThat(byCategory.getProductAmountKey()).isEqualTo("amount");
    }

    @Test
    @DisplayName("textDateColumn：段与摘要组置 yyyy-MM-dd 文本日期列并标记 textDate；普通 dateColumn 不标记")
    void 文本日期列装配() {
        Segment segment = new Segment(CrmReportSource.ATTENDANCE);
        assertThat(segment.textDateColumn("check_date")).isSameAs(segment);
        assertThat(segment.getDateColumn()).isEqualTo("check_date");
        assertThat(segment.isTextDate()).isTrue();

        Segment timestamp = new Segment(CrmReportSource.ORDER).dateColumn("order_date");
        assertThat(timestamp.getDateColumn()).isEqualTo("order_date");
        assertThat(timestamp.isTextDate()).isFalse();

        SummaryGroup group = new SummaryGroup(CrmReportSource.ATTENDANCE);
        assertThat(group.isTextDate()).isFalse();
        assertThat(group.textDateColumn("check_date")).isSameAs(group);
        assertThat(group.getDateColumn()).isEqualTo("check_date");
        assertThat(group.isTextDate()).isTrue();

        SummaryGroup plain = new SummaryGroup(CrmReportSource.PAYMENT).dateColumn("payment_date");
        assertThat(plain.isTextDate()).isFalse();
    }

    @Test
    @DisplayName("Condition：等值条件占位 {0}，取值走绑定参数不拼 SQL；多占位按序绑定")
    void 条件占位与绑定() {
        Condition eq = Condition.eq("status", "approved");
        assertThat(eq.getSql()).isEqualTo("status = {0}");
        assertThat(eq.getValues()).containsExactly("approved");

        Condition multi = new Condition("a = {0} AND b = {1}", 1L, "x");
        assertThat(multi.getValues()).containsExactly(1L, "x");
    }

    @Test
    @DisplayName("ReportField：text 非数值 / num 数值，key 与表达式原样保留")
    void 输出列两种形态() {
        ReportField text = ReportField.text("name", "customer_name");
        assertThat(text.isNumeric()).isFalse();
        assertThat(text.getKey()).isEqualTo("name");
        assertThat(text.getExpression()).isEqualTo("customer_name");
        ReportField num = ReportField.num("amount", "COALESCE(SUM(amount), 0)");
        assertThat(num.isNumeric()).isTrue();
    }

    @Test
    @DisplayName("Derivation 六工厂：kind/分子/分母对应关系锁定（单列算法分母为 null）")
    void 派生列工厂() {
        Derivation share = Derivation.shareTotal("newRatio", "newCustomer");
        assertThat(share.getKind()).isEqualTo(DerivationKind.SHARE_TOTAL);
        assertThat(share.getOutputKey()).isEqualTo("newRatio");
        assertThat(share.getNumerator()).isEqualTo("newCustomer");
        assertThat(share.getDenominator()).isNull();

        assertThat(Derivation.rankDesc("rank", "amount").getKind()).isEqualTo(DerivationKind.RANK_DESC);
        assertThat(Derivation.growth("g", "amount").getKind()).isEqualTo(DerivationKind.GROWTH);

        Derivation ratio = Derivation.ratio("finishRate", "finishCount", "targetCount");
        assertThat(ratio.getKind()).isEqualTo(DerivationKind.RATIO);
        assertThat(ratio.getNumerator()).isEqualTo("finishCount");
        assertThat(ratio.getDenominator()).isEqualTo("targetCount");

        assertThat(Derivation.average("avg", "amount", "qty").getKind()).isEqualTo(DerivationKind.AVERAGE);
        assertThat(Derivation.minus("diff", "a", "b").getKind()).isEqualTo(DerivationKind.MINUS);
    }

    @Test
    @DisplayName("SummaryItem：直接聚合项 expression 非空 op 为 null；派生项 expression 为 null 按 label 运算")
    void 摘要项两种形态() {
        SummaryItem direct = SummaryItem.of("c", "新增客户", "COUNT(1)", null);
        assertThat(direct.getAlias()).isEqualTo("c");
        assertThat(direct.getLabel()).isEqualTo("新增客户");
        assertThat(direct.getExpression()).isEqualTo("COUNT(1)");
        assertThat(direct.getOp()).isNull();
        assertThat(direct.getOperands()).isEmpty();

        SummaryItem derived = SummaryItem.derived("unpaid", "未回款金额", "¥",
                SummaryOp.MINUS, "订单总金额", "已回款金额");
        assertThat(derived.getExpression()).isNull();
        assertThat(derived.getOp()).isEqualTo(SummaryOp.MINUS);
        assertThat(derived.getUnit()).isEqualTo("¥");
        assertThat(derived.getOperands()).containsExactly("订单总金额", "已回款金额");
    }

    @Test
    @DisplayName("SummaryGroup / ChartSeries：默认归属列与流式装配、系列取值列按序保留")
    void 摘要组与图表系列() {
        SummaryGroup group = new SummaryGroup(CrmReportSource.PAYMENT);
        assertThat(group.getOwnerColumn()).isEqualTo("owner_id");
        assertThat(group.getDeptColumn()).isEqualTo("dept_id");
        SummaryItem item = SummaryItem.of("c", "计数", "COUNT(1)", null);
        assertThat(group.item(item).dateColumn("payment_date")
                .condition(Condition.eq("status", "approved"))
                .ownerColumn("creator_id").deptColumn("d_id")
                .statusColumn("s").sourceColumn("src").stageColumn("st")).isSameAs(group);
        assertThat(group.getItems()).containsExactly(item);
        assertThat(group.getDateColumn()).isEqualTo("payment_date");
        assertThat(group.getConditions()).hasSize(1);
        assertThat(group.getOwnerColumn()).isEqualTo("creator_id");
        assertThat(group.getDeptColumn()).isEqualTo("d_id");
        assertThat(group.getStatusColumn()).isEqualTo("s");
        assertThat(group.getSourceColumn()).isEqualTo("src");
        assertThat(group.getStageColumn()).isEqualTo("st");

        ChartSeries series = new ChartSeries("目标金额", "time", "targetAmount", "dealAmount");
        assertThat(series.getName()).isEqualTo("目标金额");
        assertThat(series.getCategoryKey()).isEqualTo("time");
        assertThat(series.getValueKeys()).containsExactly("targetAmount", "dealAmount");
    }

    @Test
    @DisplayName("枚举全集：MergeMode 4 值 / DerivationKind 6 值 / SummaryOp 4 值")
    void 枚举全集() {
        assertThat(MergeMode.values()).extracting(Enum::name)
                .containsExactly("NONE", "BY_GROUP", "BY_CUSTOMER", "PRODUCT");
        assertThat(DerivationKind.values()).extracting(Enum::name)
                .containsExactly("SHARE_TOTAL", "RANK_DESC", "GROWTH", "RATIO", "AVERAGE", "MINUS");
        assertThat(SummaryOp.values()).extracting(Enum::name)
                .containsExactly("MINUS", "PLUS", "RATIO100", "AVERAGE");
    }
}