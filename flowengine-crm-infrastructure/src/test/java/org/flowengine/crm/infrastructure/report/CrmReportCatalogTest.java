package org.flowengine.crm.infrastructure.report;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link CrmReportCatalog} 登记表契约锁定。
 *
 * <p>39 张报表的 key 与前端定义表逐字一致（前端按 key 跳路由取数），
 * key 全集、find 的 trim/null/未知语义、all() 只读、与列文案表的交叉一致性全部锁住。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CrmReportCatalog 登记表契约锁定")
class CrmReportCatalogTest {

    /** 39 张报表 key 全集（记录 12 + 汇总 10 + 维度 8 + 业务域 9） */
    private static final List<String> ALL_KEYS = List.of(
            "lead-record", "customer-record", "opportunity-record", "order-record",
            "deal-order", "deal-order-detail", "deal-opportunity", "invoice-record",
            "payment-record", "payment-plan-record", "sales-funnel", "sales-forecast",
            "group-product", "group-category", "group-time", "group-create-by",
            "group-create-time", "group-owner", "group-country", "group-province",
            "group-payment-plan", "group-deal-opportunity",
            "dim-city", "dim-industry", "dim-status", "dim-level", "dim-source",
            "dim-follow-target", "dim-follow-type", "dim-follow-count",
            "money-deal", "money-payment", "mass-sms", "mass-email",
            "domain-office", "domain-work-order", "domain-approval",
            "customer-top10", "customer-contact");

    @Test
    @DisplayName("登记表恰好 39 张，key 全集与前端定义表逐字一致，无重复")
    void 报表全集39张() {
        Collection<CrmReportDefinition> all = CrmReportCatalog.all();
        assertThat(all).hasSize(39);
        assertThat(all).extracting(CrmReportDefinition::getKey).containsExactlyElementsOf(ALL_KEYS);
        assertThat(all).extracting(CrmReportDefinition::getTitle).allSatisfy(
                title -> assertThat(title).isNotBlank());
    }

    @Test
    @DisplayName("find：精确命中；key 两侧空白被 trim；null 与未知 key 返回 null 不抛异常")
    void find语义() {
        assertThat(CrmReportCatalog.find("lead-record")).isNotNull();
        assertThat(CrmReportCatalog.find("  lead-record  ").getKey()).isEqualTo("lead-record");
        assertThat(CrmReportCatalog.find(null)).isNull();
        assertThat(CrmReportCatalog.find("no-such-report")).isNull();
        assertThat(CrmReportCatalog.find("")).isNull();
    }

    @Test
    @DisplayName("all() 返回只读视图，修改抛 UnsupportedOperationException")
    void all只读() {
        assertThatThrownBy(() -> CrmReportCatalog.all().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("交叉一致性：每张报表都有列文案；摘要 label 全部能在文案表找到（前端按 label 取值）")
    void 与列文案表交叉一致() {
        for (CrmReportDefinition def : CrmReportCatalog.all()) {
            assertThat(CrmReportColumnTitles.columns(def.getKey()))
                    .as(def.getKey() + " 应有列文案").isNotEmpty();
            List<String> labels = def.getSummaryGroups().stream()
                    .flatMap(g -> g.getItems().stream())
                    .map(CrmReportDefinition.SummaryItem::getLabel)
                    .toList();
            assertThat(CrmReportColumnTitles.summaries(def.getKey()).keySet())
                    .as(def.getKey() + " 摘要 label 应全部在文案表内")
                    .containsAll(labels);
        }
    }

    @Test
    @DisplayName("domain-office 文案表多一项「异常考勤」但定义无对应摘要组：考勤表已建（BP-05），报表引擎尚未接入考勤取数源（前端显示 —）")
    void 异常考勤文案无摘要组quirk() {
        CrmReportDefinition def = CrmReportCatalog.find("domain-office");
        List<String> labels = def.getSummaryGroups().stream()
                .flatMap(g -> g.getItems().stream())
                .map(CrmReportDefinition.SummaryItem::getLabel)
                .toList();
        assertThat(labels).containsExactly("审批处理", "完成任务", "工作报告");
        assertThat(CrmReportColumnTitles.summaries("domain-office")).containsKey("异常考勤");
    }
}