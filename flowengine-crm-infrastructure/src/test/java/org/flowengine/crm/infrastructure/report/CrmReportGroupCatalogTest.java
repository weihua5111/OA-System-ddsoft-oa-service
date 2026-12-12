package org.flowengine.crm.infrastructure.report;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Derivation;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.DerivationKind;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.MergeMode;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ReportField;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Segment;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryOp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmReportGroupCatalog} 汇总型 10 张报表定义锁定。
 *
 * <p>三种合并方式（PRODUCT 摊平 / BY_GROUP 并分组 / 单段分组）的装配口径、
 * 隐藏列、派生列与摘要 label 全部钉死。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CrmReportGroupCatalog 汇总型报表定义锁定")
class CrmReportGroupCatalogTest {

    private static CrmReportDefinition def(String key) {
        CrmReportDefinition def = CrmReportCatalog.find(key);
        assertThat(def).as(key).isNotNull();
        return def;
    }

    @Test
    @DisplayName("10 张全部注册且标题逐字；汇总型不分页")
    void 汇总型全集() {
        String[][] keys = {
                {"group-product", "按产品汇总"}, {"group-category", "按分类汇总"},
                {"group-time", "按时间汇总"}, {"group-create-by", "按创建人员汇总"},
                {"group-create-time", "按创建时间汇总"}, {"group-owner", "按负责人员汇总"},
                {"group-country", "按国家分布"}, {"group-province", "按省份分布"},
                {"group-payment-plan", "回款计划汇总"}, {"group-deal-opportunity", "成交商机汇总"}};
        for (String[] pair : keys) {
            CrmReportDefinition def = def(pair[0]);
            assertThat(def.getTitle()).isEqualTo(pair[1]);
            assertThat(def.isPaged()).isFalse();
        }
    }

    @Test
    @DisplayName("按产品汇总：ORDER 单段 approved + order_date，jsonb 摊平走隐藏列，平均单价 = amount/qty 不乘 100")
    void 按产品汇总装配() {
        CrmReportDefinition def = def("group-product");
        assertThat(def.getSegments()).hasSize(1);
        Segment segment = def.getSegments().get(0);
        assertThat(segment.getSource()).isEqualTo(CrmReportSource.ORDER);
        assertThat(segment.getDateColumn()).isEqualTo("order_date");
        assertThat(segment.getConditions()).singleElement()
                .satisfies(c -> assertThat(c.getValues()).containsExactly("approved"));
        assertThat(segment.getFields()).isEmpty();
        assertThat(segment.getHiddenFields()).extracting(ReportField::getKey)
                .containsExactly("productsJson", "orderMonth");
        assertThat(segment.getHiddenFields().get(0).getExpression()).isEqualTo(CrmReportSpec.orderProductsText());
        assertThat(segment.getHiddenFields().get(1).getExpression()).isEqualTo(CrmReportSpec.monthOf("order_date"));
        assertThat(def.getMergeMode()).isEqualTo(MergeMode.PRODUCT);
        assertThat(def.getProductNameKey()).isEqualTo("name");
        assertThat(def.getProductNoKey()).isEqualTo("productNo");
        assertThat(def.getProductTimeKey()).isNull();
        assertThat(def.getProductQtyKey()).isEqualTo("qty");
        assertThat(def.getProductAmountKey()).isEqualTo("amount");
        assertThat(def.getDerivations()).singleElement().satisfies(d -> {
            assertThat(d.getKind()).isEqualTo(DerivationKind.AVERAGE);
            assertThat(d.getOutputKey()).isEqualTo("avgUnitPrice");
            assertThat(d.getNumerator()).isEqualTo("amount");
            assertThat(d.getDenominator()).isEqualTo("qty");
        });
        assertThat(def.getSummaryGroups().get(0).getItems()).extracting(SummaryItem::getExpression)
                .containsExactly(CrmReportSpec.productSum("products", "quantity"),
                        CrmReportSpec.productSum("products", "amount"));
    }

    @Test
    @DisplayName("按分类汇总：productCategory 置空 name/no/time，摊平文本带一级分类（未分类兜底）")
    void 按分类汇总装配() {
        CrmReportDefinition def = def("group-category");
        assertThat(def.getMergeMode()).isEqualTo(MergeMode.PRODUCT);
        assertThat(def.getProductCategoryKey()).isEqualTo("name");
        assertThat(def.getProductNameKey()).isNull();
        assertThat(def.getProductNoKey()).isNull();
        assertThat(def.getProductTimeKey()).isNull();
        assertThat(def.getSegments().get(0).getHiddenFields().get(0).getExpression())
                .isEqualTo(CrmReportSpec.orderProductsCategoryText());
    }

    @Test
    @DisplayName("按时间汇总：时间列 time，销售额环比增长 GROWTH(amount)")
    void 按时间汇总装配() {
        CrmReportDefinition def = def("group-time");
        assertThat(def.getProductTimeKey()).isEqualTo("time");
        assertThat(def.getProductNameKey()).isNull();
        assertThat(def.getProductNoKey()).isNull();
        assertThat(def.getDerivations()).singleElement().satisfies(d -> {
            assertThat(d.getKind()).isEqualTo(DerivationKind.GROWTH);
            assertThat(d.getOutputKey()).isEqualTo("salesGrowth");
            assertThat(d.getNumerator()).isEqualTo("amount");
        });
    }

    @Test
    @DisplayName("按创建人员汇总：四表各按创建人分组，GROUP BY 用 create_by 原始列避免子查询分组报错")
    void 按创建人员汇总装配() {
        CrmReportDefinition def = def("group-create-by");
        assertThat(def.getSegments()).hasSize(4);
        CrmReportSource[] sources = {CrmReportSource.LEAD, CrmReportSource.OPPORTUNITY,
                CrmReportSource.CUSTOMER, CrmReportSource.ORDER};
        String[] tables = {"fe_crm_lead", "fe_crm_opportunity", "fe_crm_customer", "fe_crm_order"};
        for (int i = 0; i < 4; i++) {
            Segment segment = def.getSegments().get(i);
            assertThat(segment.getSource()).isEqualTo(sources[i]);
            assertThat(segment.getDateColumn()).isEqualTo("create_time");
            assertThat(segment.getGroupExpression()).isEqualTo(CrmReportSpec.creatorName(tables[i]));
            assertThat(segment.getGroupByExpression()).isEqualTo("create_by");
            assertThat(segment.getGroupKey()).isEqualTo("employeeName");
        }
        assertThat(def.getSegments().get(2).getFields()).extracting(ReportField::getKey)
                .containsExactly("deptName", "customerCount");
        assertThat(def.getMergeMode()).isEqualTo(MergeMode.BY_GROUP);
        assertThat(def.getMergeKey()).isEqualTo("employeeName");
        assertThat(def.getSummaryGroups()).hasSize(4);
        assertThat(def.getSummaryGroups()).extracting(g -> g.getItems().get(0).getLabel())
                .containsExactly("新增线索", "新增商机", "新增客户", "新增订单");
    }

    @Test
    @DisplayName("按创建时间/按负责人员汇总：月折叠 TO_CHAR 与 owner_name 分组，BY_GROUP time/employeeName")
    void 时间与负责人分组口径() {
        CrmReportDefinition byTime = def("group-create-time");
        assertThat(byTime.getSegments()).hasSize(4);
        for (Segment segment : byTime.getSegments()) {
            assertThat(segment.getGroupExpression()).isEqualTo("TO_CHAR(create_time, 'YYYY-MM')");
            assertThat(segment.getGroupKey()).isEqualTo("time");
        }
        assertThat(byTime.getMergeMode()).isEqualTo(MergeMode.BY_GROUP);
        assertThat(byTime.getMergeKey()).isEqualTo("time");

        CrmReportDefinition byOwner = def("group-owner");
        for (Segment segment : byOwner.getSegments()) {
            assertThat(segment.getGroupExpression()).isEqualTo("owner_name");
            assertThat(segment.getGroupKey()).isEqualTo("employeeName");
            assertThat(segment.getGroupByExpression()).isNull();
        }
        assertThat(byOwner.getMergeKey()).isEqualTo("employeeName");
    }

    @Test
    @DisplayName("按国家/省份分布：国家用省份推导 CASE，占比 SHARE_TOTAL + 名次 RANK_DESC，无摘要组")
    void 国家省份分布装配() {
        CrmReportDefinition country = def("group-country");
        assertThat(country.getSegments().get(0).getGroupExpression()).isEqualTo(CrmReportSpec.countryOfProvince());
        assertThat(country.getSegments().get(0).getGroupKey()).isEqualTo("name");
        assertThat(country.getSegments().get(0).getFields().get(0).getExpression()).isEqualTo("COUNT(1)");
        assertThat(country.getDerivations()).extracting(Derivation::getKind)
                .containsExactly(DerivationKind.SHARE_TOTAL, DerivationKind.RANK_DESC);
        assertThat(country.getDerivations()).extracting(Derivation::getOutputKey)
                .containsExactly("newRatio", "rank");
        assertThat(country.getSummaryGroups()).isEmpty();

        CrmReportDefinition province = def("group-province");
        assertThat(province.getSegments().get(0).getGroupExpression()).isEqualTo("province");
        assertThat(province.getDerivations()).extracting(Derivation::getOutputKey)
                .containsExactly("newRatio", "rank");
    }

    @Test
    @DisplayName("回款计划汇总：计划+开票两段 BY_GROUP time，完成率 RATIO / 未完成 MINUS；列「未完成金额」与摘要「未成交金额」双文案是前端契约有意保留")
    void 回款计划汇总装配与文案quirk() {
        CrmReportDefinition def = def("group-payment-plan");
        assertThat(def.getSegments()).hasSize(2);
        assertThat(def.getSegments().get(0).getSource()).isEqualTo(CrmReportSource.PAYMENT_PLAN);
        assertThat(def.getSegments().get(0).getDateColumn()).isEqualTo("plan_date");
        assertThat(def.getSegments().get(1).getSource()).isEqualTo(CrmReportSource.INVOICE);
        assertThat(def.getSegments().get(1).getDateColumn()).isEqualTo("invoice_date");
        assertThat(def.getSegments().get(1).getConditions()).singleElement()
                .satisfies(c -> assertThat(c.getValues()).containsExactly("issued"));
        assertThat(def.getMergeMode()).isEqualTo(MergeMode.BY_GROUP);
        assertThat(def.getMergeKey()).isEqualTo("time");
        assertThat(def.getDerivations()).extracting(Derivation::getOutputKey)
                .containsExactly("finishRate", "unfinishedAmount");
        assertThat(def.getDerivations().get(0).getKind()).isEqualTo(DerivationKind.RATIO);
        assertThat(def.getDerivations().get(0).getNumerator()).isEqualTo("receivedAmount");
        assertThat(def.getDerivations().get(0).getDenominator()).isEqualTo("targetAmount");
        assertThat(def.getDerivations().get(1).getKind()).isEqualTo(DerivationKind.MINUS);

        List<SummaryItem> items = def.getSummaryGroups().get(0).getItems();
        assertThat(items).extracting(SummaryItem::getLabel)
                .containsExactly("计划回款金额", "已完成金额", "完成率", "未成交金额");
        assertThat(items.get(2).getOp()).isEqualTo(SummaryOp.RATIO100);
        assertThat(items.get(2).getOperands()).containsExactly("已完成金额", "计划回款金额");
        assertThat(items.get(3).getOp()).isEqualTo(SummaryOp.MINUS);
        assertThat(items.get(3).getOperands()).containsExactly("计划回款金额", "已完成金额");
        assertThat(def.getSummaryGroups()).hasSize(2);
        assertThat(def.getSummaryGroups().get(1).getSource()).isEqualTo(CrmReportSource.INVOICE);
        assertThat(def.getSummaryGroups().get(1).getItems()).extracting(SummaryItem::getLabel)
                .containsExactly("已开票金额");
        // 双文案有意保留：前端定义表（20261030 注释）写明原型两处文案不同、两处都按原文保留；
        // 统计条按 label 取值、列文案表由前端生成，后端单改任何一处都会破坏逐字契约。
        assertThat(CrmReportColumnTitles.columns("group-payment-plan"))
                .anySatisfy(c -> {
                    assertThat(c[0]).isEqualTo("unfinishedAmount");
                    assertThat(c[1]).isEqualTo("未完成金额");
                });
    }

    @Test
    @DisplayName("成交商机汇总：won + actual_close_date 月折叠，双 GROWTH + 平均客单价 AVERAGE")
    void 成交商机汇总装配() {
        CrmReportDefinition def = def("group-deal-opportunity");
        Segment segment = def.getSegments().get(0);
        assertThat(segment.getSource()).isEqualTo(CrmReportSource.OPPORTUNITY);
        assertThat(segment.getDateColumn()).isEqualTo("actual_close_date");
        assertThat(segment.getConditions()).singleElement()
                .satisfies(c -> assertThat(c.getValues()).containsExactly("won"));
        assertThat(segment.getGroupExpression()).isEqualTo("TO_CHAR(actual_close_date, 'YYYY-MM')");
        assertThat(def.getDerivations()).extracting(Derivation::getOutputKey)
                .containsExactly("dealCountGrowth", "dealAmountGrowth", "avgAmount");
        assertThat(def.getDerivations().get(2).getKind()).isEqualTo(DerivationKind.AVERAGE);
        assertThat(def.getDerivations().get(2).getNumerator()).isEqualTo("dealAmount");
        assertThat(def.getDerivations().get(2).getDenominator()).isEqualTo("dealCount");
    }
}