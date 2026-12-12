package org.flowengine.crm.infrastructure.report;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.MergeMode;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ReportField;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Segment;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryGroup;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryOp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmReportRecordCatalog} 记录型 12 张报表定义锁定。
 *
 * <p>口径核心：各报表按各自的业务时间列过滤（创建/签单/开票/回款/计划/预计签单），
 * 全部明细分页；成交类只算 approved/won；「未回款金额」是摘要派生 MINUS。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CrmReportRecordCatalog 记录型报表定义锁定")
class CrmReportRecordCatalogTest {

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
    @DisplayName("12 张全部注册：标题逐字、全部明细分页、单段不合并")
    void 记录型全集与分页口径() {
        Map<String, String> titles = Map.ofEntries(
                Map.entry("lead-record", "线索记录报表"),
                Map.entry("customer-record", "客户记录报表"),
                Map.entry("opportunity-record", "商机记录报表"),
                Map.entry("order-record", "订单记录报表"),
                Map.entry("deal-order", "成交订单报表"),
                Map.entry("deal-order-detail", "成交订单报表（产品明细）"),
                Map.entry("deal-opportunity", "成交商机报表"),
                Map.entry("invoice-record", "开票记录报表"),
                Map.entry("payment-record", "回款记录报表"),
                Map.entry("payment-plan-record", "计划回款报表"),
                Map.entry("sales-funnel", "销售漏斗报表"),
                Map.entry("sales-forecast", "销售预测报表"));
        titles.forEach((key, title) -> {
            CrmReportDefinition def = def(key);
            assertThat(def.getTitle()).isEqualTo(title);
            assertThat(def.isPaged()).as(key + " 应分页").isTrue();
            assertThat(def.getMergeMode()).isEqualTo(MergeMode.NONE);
            assertThat(def.getSegments()).hasSize(1);
        });
    }

    @Test
    @DisplayName("业务时间列口径：创建/签单/实际成交/开票/回款/计划/预计签单各按各的列过滤")
    void 业务时间列口径() {
        Map<String, String> dateColumns = Map.ofEntries(
                Map.entry("lead-record", "create_time"),
                Map.entry("customer-record", "create_time"),
                Map.entry("opportunity-record", "create_time"),
                Map.entry("order-record", "create_time"),
                Map.entry("deal-order", "order_date"),
                Map.entry("deal-order-detail", "order_date"),
                Map.entry("deal-opportunity", "actual_close_date"),
                Map.entry("invoice-record", "invoice_date"),
                Map.entry("payment-record", "payment_date"),
                Map.entry("payment-plan-record", "plan_date"),
                Map.entry("sales-funnel", "expected_close_date"),
                Map.entry("sales-forecast", "expected_close_date"));
        dateColumns.forEach((key, column) -> {
            assertThat(def(key).getSegments().get(0).getDateColumn()).as(key).isEqualTo(column);
            assertThat(def(key).getSummaryGroups().get(0).getDateColumn()).as(key + " 摘要").isEqualTo(column);
        });
    }

    @Test
    @DisplayName("固定条件口径：成交订单 approved / 成交商机 won / 开票 issued / 回款 approved，记录型无固定条件")
    void 固定条件口径() {
        assertThat(def("deal-order").getSegments().get(0).getConditions())
                .singleElement().satisfies(c -> {
                    assertThat(c.getSql()).isEqualTo("order_status = {0}");
                    assertThat(c.getValues()).containsExactly("approved");
                });
        assertThat(def("deal-order-detail").getSegments().get(0).getConditions()).hasSize(1);
        assertThat(def("deal-opportunity").getSegments().get(0).getConditions())
                .singleElement().satisfies(c -> assertThat(c.getValues()).containsExactly("won"));
        assertThat(def("invoice-record").getSegments().get(0).getConditions())
                .singleElement().satisfies(c -> assertThat(c.getValues()).containsExactly("issued"));
        assertThat(def("payment-record").getSegments().get(0).getConditions())
                .singleElement().satisfies(c -> assertThat(c.getValues()).containsExactly("approved"));
        for (String key : List.of("lead-record", "customer-record", "opportunity-record", "order-record")) {
            assertThat(def(key).getSegments().get(0).getConditions()).as(key).isEmpty();
        }
    }

    @Test
    @DisplayName("筛选列口径：线索/客户 status+source，商机 stage，成交商机 stage+source，订单 order_status")
    void 筛选列口径() {
        for (String key : List.of("lead-record", "customer-record")) {
            Segment segment = def(key).getSegments().get(0);
            assertThat(segment.getStatusColumn()).isEqualTo("status");
            assertThat(segment.getSourceColumn()).isEqualTo("source");
        }
        assertThat(def("opportunity-record").getSegments().get(0).getStageColumn()).isEqualTo("stage");
        assertThat(def("deal-opportunity").getSegments().get(0).getStageColumn()).isEqualTo("stage");
        assertThat(def("deal-opportunity").getSegments().get(0).getSourceColumn()).isEqualTo("source");
        assertThat(def("deal-opportunity").getSummaryGroups().get(0).getSourceColumn()).isEqualTo("source");
        assertThat(def("order-record").getSegments().get(0).getStatusColumn()).isEqualTo("order_status");
    }

    @Test
    @DisplayName("order-record：三组摘要，未回款金额 = 订单总金额 − 已回款金额（MINUS 派生，单位 ¥）")
    void 订单记录三组摘要与派生() {
        CrmReportDefinition def = def("order-record");
        assertThat(def.getSummaryGroups()).hasSize(3);
        SummaryGroup order = def.getSummaryGroups().get(0);
        assertThat(order.getSource()).isEqualTo(CrmReportSource.ORDER);
        assertThat(order.getItems()).extracting(SummaryItem::getLabel).containsExactly("订单数量", "订单总金额");
        SummaryGroup paid = def.getSummaryGroups().get(1);
        assertThat(paid.getSource()).isEqualTo(CrmReportSource.PAYMENT);
        assertThat(paid.getDateColumn()).isEqualTo("payment_date");
        assertThat(paid.getConditions()).hasSize(1);
        assertThat(paid.getItems()).extracting(SummaryItem::getLabel).containsExactly("已回款金额");
        SummaryGroup unpaid = def.getSummaryGroups().get(2);
        assertThat(unpaid.getSource()).isEqualTo(CrmReportSource.PAYMENT);
        SummaryItem item = unpaid.getItems().get(0);
        assertThat(item.getAlias()).isEqualTo("unpaidAmount");
        assertThat(item.getLabel()).isEqualTo("未回款金额");
        assertThat(item.getUnit()).isEqualTo("¥");
        assertThat(item.getOp()).isEqualTo(SummaryOp.MINUS);
        assertThat(item.getExpression()).isNull();
        assertThat(item.getOperands()).containsExactly("订单总金额", "已回款金额");
    }

    @Test
    @DisplayName("deal-opportunity：source 列取商机表 source 并翻中文（BP-09 补列后修复，旧现状「有列无取值」已废弃）")
    void 成交商机来源取值() {
        Segment segment = def("deal-opportunity").getSegments().get(0);
        assertThat(segment.getFields()).extracting(ReportField::getKey)
                .containsExactly("title", "customerName", "stage", "dealDate", "source", "ownerName");
        assertThat(field(segment, "source").getExpression())
                .isEqualTo(CrmReportSpec.opportunitySourceName());
        assertThat(field(segment, "source").isNumeric()).isFalse();
        assertThat(CrmReportColumnTitles.columns("deal-opportunity"))
                .anySatisfy(c -> assertThat(c[0]).isEqualTo("source"));
    }

    @Test
    @DisplayName("payment-plan-record：期次列用窗口函数拼「第N期(共M期)」，金额取 plan_amount")
    void 计划回款期次窗口表达式() {
        Segment segment = def("payment-plan-record").getSegments().get(0);
        assertThat(field(segment, "amount").getExpression()).isEqualTo("plan_amount");
        assertThat(field(segment, "period").getExpression()).isEqualTo(
                "'第' || ROW_NUMBER() OVER (PARTITION BY order_id ORDER BY plan_date) "
                        + "|| '期(共' || COUNT(*) OVER (PARTITION BY order_id) || '期)'");
    }

    @Test
    @DisplayName("sales-funnel 与 sales-forecast 定义同构是有意设计（前端两条定义逐字相同，差异在分析页）：概率金额 = amount * probability / 100")
    void 漏斗与预测同构() {
        Segment funnel = def("sales-funnel").getSegments().get(0);
        Segment forecast = def("sales-forecast").getSegments().get(0);
        assertThat(forecast.getFields()).extracting(ReportField::getKey)
                .containsExactlyElementsOf(funnel.getFields().stream().map(ReportField::getKey).toList());
        assertThat(field(funnel, "probabilityAmount").getExpression()).isEqualTo("amount * probability / 100");
        assertThat(field(funnel, "probabilityAmount").isNumeric()).isTrue();
        SummaryItem probabilitySummary = def("sales-funnel").getSummaryGroups().get(0).getItems().get(2);
        assertThat(probabilitySummary.getLabel()).isEqualTo("概率金额");
        assertThat(probabilitySummary.getExpression()).isEqualTo("COALESCE(SUM(amount * probability / 100), 0)");
        assertThat(def("sales-forecast").getSummaryGroups().get(0).getItems())
                .extracting(SummaryItem::getLabel)
                .containsExactlyElementsOf(def("sales-funnel").getSummaryGroups().get(0).getItems()
                        .stream().map(SummaryItem::getLabel).toList());
    }

    @Test
    @DisplayName("lead-record：创建人员走 sys_user 关联子查询，六列 key 与表达式锁定")
    void 线索记录列口径() {
        Segment segment = def("lead-record").getSegments().get(0);
        assertThat(segment.getFields()).extracting(ReportField::getKey)
                .containsExactly("customerName", "contactName", "status", "createTime", "creatorName", "ownerName");
        assertThat(field(segment, "creatorName").getExpression())
                .isEqualTo(CrmReportSpec.creatorName("fe_crm_lead"));
        assertThat(field(segment, "customerName").getExpression()).isEqualTo("customer_name");
    }
}