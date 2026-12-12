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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmReportDimensionCatalog} 维度型 8 张报表定义锁定。
 *
 * <p>客户维度五张同构：客户明细 + 回款明细两段按客户映射回维度（BY_CUSTOMER），
 * 「新增客户」走计数而不是求和（mergeCount），取数上限 20000。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CrmReportDimensionCatalog 维度型报表定义锁定")
class CrmReportDimensionCatalogTest {

    private static CrmReportDefinition def(String key) {
        CrmReportDefinition def = CrmReportCatalog.find(key);
        assertThat(def).as(key).isNotNull();
        return def;
    }

    private static ReportField field(Segment segment, String key) {
        return segment.getFields().stream()
                .filter(f -> f.getKey().equals(key))
                .findFirst().orElseThrow(() -> new AssertionError("缺列: " + key));
    }

    @Test
    @DisplayName("8 张全部注册且标题逐字")
    void 维度型全集() {
        Map<String, String> titles = Map.of(
                "dim-city", "所在城市", "dim-industry", "所属行业", "dim-status", "客户状态",
                "dim-level", "客户星级", "dim-source", "客户来源", "dim-follow-target", "跟进对象",
                "dim-follow-type", "跟进类型", "dim-follow-count", "跟进次数");
        titles.forEach((key, title) -> assertThat(def(key).getTitle()).isEqualTo(title));
    }

    @Test
    @DisplayName("客户维度五张同构：BY_CUSTOMER name + mergeCount newCustomer + 两段 limit 20000 + 回款只算 approved")
    void 客户维度五张同构() {
        Map<String, String> dimensionExpressions = Map.of(
                "dim-city", "city",
                "dim-industry", "industry",
                "dim-status", CrmReportSpec.customerStatusName(),
                "dim-level", CrmReportSpec.customerLevelName(),
                "dim-source", CrmReportSpec.customerSourceName());
        dimensionExpressions.forEach((key, expression) -> {
            CrmReportDefinition def = def(key);
            assertThat(def.getSegments()).hasSize(2);

            Segment customer = def.getSegments().get(0);
            assertThat(customer.getSource()).isEqualTo(CrmReportSource.CUSTOMER);
            assertThat(customer.getDateColumn()).isEqualTo("create_time");
            assertThat(customer.getGroupExpression()).isEqualTo(expression);
            assertThat(customer.getGroupKey()).isEqualTo("name");
            assertThat(customer.getLimit()).isEqualTo(20000);
            assertThat(customer.getHiddenFields()).singleElement().satisfies(h -> {
                assertThat(h.getKey()).isEqualTo("customerId");
                assertThat(h.getExpression()).isEqualTo("id");
            });
            assertThat(field(customer, "followupCount").getExpression()).isEqualTo("followup_count");
            assertThat(field(customer, "dealCount").getExpression()).isEqualTo("deal_count");
            assertThat(field(customer, "dealAmount").getExpression()).isEqualTo("total_amount");

            Segment payment = def.getSegments().get(1);
            assertThat(payment.getSource()).isEqualTo(CrmReportSource.PAYMENT);
            assertThat(payment.getDateColumn()).isEqualTo("payment_date");
            assertThat(payment.getConditions()).singleElement()
                    .satisfies(c -> assertThat(c.getValues()).containsExactly("approved"));
            assertThat(payment.getLimit()).isEqualTo(20000);
            assertThat(payment.getHiddenFields()).singleElement().satisfies(h -> {
                assertThat(h.getKey()).isEqualTo("customerId");
                assertThat(h.getExpression()).isEqualTo("customer_id");
            });
            assertThat(field(payment, "receivedAmount").getExpression()).isEqualTo("amount");

            assertThat(def.getMergeMode()).isEqualTo(MergeMode.BY_CUSTOMER);
            assertThat(def.getMergeKey()).isEqualTo("name");
            assertThat(def.getMergeCountKey()).isEqualTo("newCustomer");
            assertThat(def.getDerivations()).singleElement().satisfies(d -> {
                assertThat(d.getKind()).isEqualTo(DerivationKind.SHARE_TOTAL);
                assertThat(d.getOutputKey()).isEqualTo("newRatio");
                assertThat(d.getNumerator()).isEqualTo("newCustomer");
            });
            assertThat(def.getSummaryGroups()).singleElement().satisfies(g -> {
                assertThat(g.getSource()).isEqualTo(CrmReportSource.CUSTOMER);
                assertThat(g.getDateColumn()).isEqualTo("create_time");
                assertThat(g.getItems()).singleElement().satisfies(item -> {
                    assertThat(item.getLabel()).isEqualTo("新增客户");
                    assertThat(item.getExpression()).isEqualTo("COUNT(1)");
                });
            });
        });
    }

    @Test
    @DisplayName("跟进对象：FOLLOWUP 按创建人分组，四类对象计数 CASE biz_type，部门名 MAX 关联子查询")
    void 跟进对象装配() {
        CrmReportDefinition def = def("dim-follow-target");
        Segment segment = def.getSegments().get(0);
        assertThat(segment.getSource()).isEqualTo(CrmReportSource.FOLLOWUP);
        assertThat(segment.getDateColumn()).isEqualTo("follow_time");
        assertThat(segment.getOwnerColumn()).isEqualTo("creator_id");
        assertThat(segment.getGroupExpression()).isEqualTo("creator_name");
        assertThat(segment.getGroupKey()).isEqualTo("employeeName");
        assertThat(field(segment, "deptName").getExpression())
                .isEqualTo("MAX(" + CrmReportSpec.deptName("fe_crm_followup") + ")");
        assertThat(field(segment, "followupCount").getExpression()).isEqualTo("COUNT(1)");
        Map<String, String> bizTypes = Map.of(
                "leadCount", "lead", "customerCount", "customer",
                "opportunityCount", "opportunity", "orderCount", "order");
        bizTypes.forEach((key, bizType) -> assertThat(field(segment, key).getExpression())
                .isEqualTo("COALESCE(SUM(CASE WHEN biz_type = '" + bizType + "' THEN 1 ELSE 0 END), 0)"));
        assertThat(def.getSummaryGroups().get(0).getItems()).extracting(SummaryItem::getLabel)
                .containsExactly("跟进次数", "跟进线索次数", "跟进客户次数", "跟进商机次数", "跟进订单次数");
    }

    @Test
    @DisplayName("跟进类型：七类 follow_type 计数列与摘要 label 逐字（到访/电话/微信/短信/邮件/QQ/其它）")
    void 跟进类型装配() {
        CrmReportDefinition def = def("dim-follow-type");
        Segment segment = def.getSegments().get(0);
        String[] types = {"visit", "phone", "wechat", "sms", "email", "qq", "other"};
        for (String type : types) {
            assertThat(field(segment, type).getExpression())
                    .isEqualTo("COALESCE(SUM(CASE WHEN follow_type = '" + type + "' THEN 1 ELSE 0 END), 0)");
        }
        assertThat(def.getSummaryGroups().get(0).getItems()).extracting(SummaryItem::getLabel)
                .containsExactly("跟进次数", "到访", "电话", "微信", "短信", "邮件", "QQ", "其它");
    }

    @Test
    @DisplayName("跟进次数：TARGET 表 metric=followup + period=month，目标取 target_count 完成取 achieved_count，完成率 RATIO100")
    void 跟进次数目标口径() {
        CrmReportDefinition def = def("dim-follow-count");
        Segment segment = def.getSegments().get(0);
        assertThat(segment.getSource()).isEqualTo(CrmReportSource.TARGET);
        assertThat(segment.getConditions()).hasSize(2);
        assertThat(segment.getConditions().get(0).getValues()).containsExactly("followup");
        assertThat(segment.getConditions().get(1).getValues()).containsExactly("month");
        assertThat(segment.getGroupExpression()).isEqualTo(
                "CASE WHEN year IS NULL OR month IS NULL THEN '未知' "
                        + "ELSE TO_CHAR(make_date(year, month, 1), 'YYYY-MM') END");
        assertThat(segment.getGroupKey()).isEqualTo("time");
        assertThat(field(segment, "targetCount").getExpression()).isEqualTo("COALESCE(SUM(target_count), 0)");
        assertThat(field(segment, "finishCount").getExpression()).isEqualTo("COALESCE(SUM(achieved_count), 0)");
        assertThat(def.getDerivations()).singleElement().satisfies(d -> {
            assertThat(d.getKind()).isEqualTo(DerivationKind.RATIO);
            assertThat(d.getOutputKey()).isEqualTo("finishRate");
            assertThat(d.getNumerator()).isEqualTo("finishCount");
            assertThat(d.getDenominator()).isEqualTo("targetCount");
        });
        List<SummaryItem> items = def.getSummaryGroups().get(0).getItems();
        assertThat(items).extracting(SummaryItem::getLabel).containsExactly("目标数量", "完成数量", "完成率");
        assertThat(items.get(2).getOp()).isEqualTo(SummaryOp.RATIO100);
        assertThat(items.get(2).getUnit()).isEqualTo("%");
        assertThat(items.get(2).getOperands()).containsExactly("完成数量", "目标数量");
    }
}