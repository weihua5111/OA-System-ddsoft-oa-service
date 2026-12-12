package org.flowengine.crm.infrastructure.report;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Condition;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ReportField;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Segment;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmReportSpec} 书写 helper 的表达式口径锁定。
 *
 * <p>这些 helper 拼出来的 SQL 表达式是 39 张报表的取数口径源头，
 * 关联子查询 / CASE 中文映射 / jsonb 摊平 / 省份推导国家全部逐字锁住。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CrmReportSpec 表达式口径锁定")
class CrmReportSpecTest {

    @Test
    @DisplayName("常量：NOT_DELETED='0'，COUNT_ONE='COUNT(1)'")
    void 常量锁定() {
        assertThat(CrmReportSpec.NOT_DELETED).isEqualTo("0");
        assertThat(CrmReportSpec.COUNT_ONE).isEqualTo("COUNT(1)");
    }

    @Test
    @DisplayName("seg/t/n/eq 薄包装：段取数源、文本/数值列标记、等值条件占位符 {0}")
    void 薄包装helper() {
        Segment segment = CrmReportSpec.seg(CrmReportSource.ORDER);
        assertThat(segment.getSource()).isEqualTo(CrmReportSource.ORDER);

        ReportField text = CrmReportSpec.t("customerName", "customer_name");
        assertThat(text.getKey()).isEqualTo("customerName");
        assertThat(text.getExpression()).isEqualTo("customer_name");
        assertThat(text.isNumeric()).isFalse();

        ReportField num = CrmReportSpec.n("amount", "amount");
        assertThat(num.isNumeric()).isTrue();

        Condition condition = CrmReportSpec.eq("status", "approved");
        assertThat(condition.getSql()).isEqualTo("status = {0}");
        assertThat(condition.getValues()).containsExactly("approved");
    }

    @Test
    @DisplayName("cnt/sum 摘要项：计数用 COUNT(1) 无单位，求和包 COALESCE(SUM(expr), 0)")
    void 摘要项helper() {
        SummaryItem count = CrmReportSpec.cnt("c", "新增客户");
        assertThat(count.getAlias()).isEqualTo("c");
        assertThat(count.getLabel()).isEqualTo("新增客户");
        assertThat(count.getExpression()).isEqualTo("COUNT(1)");
        assertThat(count.getUnit()).isNull();
        assertThat(count.getOp()).isNull();

        SummaryItem sum = CrmReportSpec.sum("totalAmount", "订单总金额", "amount", "¥");
        assertThat(sum.getExpression()).isEqualTo("COALESCE(SUM(amount), 0)");
        assertThat(sum.getUnit()).isEqualTo("¥");
    }

    @Test
    @DisplayName("creatorName/deptName/orderOwnerName：关联子查询逐字锁定（del_flag='0' 过滤）")
    void 关联子查询逐字() {
        assertThat(CrmReportSpec.creatorName("fe_crm_lead")).isEqualTo(
                "(SELECT u.nick_name FROM sys_user u WHERE u.del_flag = '0' AND u.user_id = fe_crm_lead.create_by)");
        assertThat(CrmReportSpec.deptName("fe_crm_followup")).isEqualTo(
                "(SELECT d.dept_name FROM sys_dept d WHERE d.del_flag = '0' AND d.dept_id = fe_crm_followup.dept_id)");
        assertThat(CrmReportSpec.orderOwnerName("fe_crm_payment")).isEqualTo(
                "(SELECT o.owner_name FROM fe_crm_order o WHERE o.del_flag = '0' AND o.id = fe_crm_payment.order_id)");
    }

    @Test
    @DisplayName("orderProducts/monthOf：jsonb 产品名拼行与月份折叠表达式逐字锁定")
    void 产品拼行与月份折叠() {
        assertThat(CrmReportSpec.orderProducts("fe_crm_order")).isEqualTo(
                "(SELECT COALESCE(string_agg(item ->> 'productName', '、'), '') "
                        + "FROM jsonb_array_elements(COALESCE(fe_crm_order.products, '[]'::jsonb)) item)");
        assertThat(CrmReportSpec.monthOf("create_time")).isEqualTo("TO_CHAR(create_time, 'YYYY-MM')");
    }

    @Test
    @DisplayName("客户状态/星级/来源 CASE 中文映射逐字锁定（兜底均为「未填写」）")
    void 客户维度CASE中文映射() {
        assertThat(CrmReportSpec.customerStatusName()).isEqualTo(
                "CASE status WHEN 'potential' THEN '潜在客户' WHEN 'following' THEN '跟进中' "
                        + "WHEN 'active' THEN '成交客户' WHEN 'lost' THEN '已流失' ELSE '未填写' END");
        assertThat(CrmReportSpec.customerLevelName()).isEqualTo(
                "CASE WHEN level IS NULL THEN '未填写' WHEN level = 1 THEN '一星' WHEN level = 2 THEN '二星' "
                        + "WHEN level = 3 THEN '三星' WHEN level = 4 THEN '四星' WHEN level = 5 THEN '五星' "
                        + "ELSE '未填写' END");
        assertThat(CrmReportSpec.customerSourceName()).isEqualTo(
                "CASE source WHEN 'visit' THEN '拜访获取' WHEN 'phone' THEN '电话获取' "
                        + "WHEN 'online' THEN '线上获取' WHEN 'referral' THEN '转介绍' WHEN 'exhibition' THEN '展会获取' "
                        + "WHEN 'other' THEN '其它' ELSE '未填写' END");
    }

    @Test
    @DisplayName("商机来源翻译与客户来源共用同一份 CASE（BP-09 补列，编码同一套，两处不许漂移）")
    void 商机来源翻译共用客户来源口径() {
        assertThat(CrmReportSpec.opportunitySourceName())
                .isEqualTo(CrmReportSpec.customerSourceName());
    }

    @Test
    @DisplayName("countryOfProvince：34 个省级行政区全在 IN 清单，null/空串/其余值都归「未知」")
    void 省份推导国家口径() {
        String sql = CrmReportSpec.countryOfProvince();
        assertThat(sql).startsWith("CASE WHEN province IS NULL OR province = '' THEN '未知' WHEN province IN (");
        assertThat(sql).endsWith(") THEN '中国' ELSE '未知' END");
        String inList = sql.substring(sql.indexOf("IN (") + 4, sql.indexOf(") THEN"));
        String[] items = inList.split(", ");
        assertThat(items).hasSize(34);
        assertThat(items).containsExactly(
                "'北京市'", "'天津市'", "'河北省'", "'山西省'", "'内蒙古自治区'", "'辽宁省'", "'吉林省'", "'黑龙江省'",
                "'上海市'", "'江苏省'", "'浙江省'", "'安徽省'", "'福建省'", "'江西省'", "'山东省'", "'河南省'",
                "'湖北省'", "'湖南省'", "'广东省'", "'广西壮族自治区'", "'海南省'", "'重庆市'", "'四川省'", "'贵州省'",
                "'云南省'", "'西藏自治区'", "'陕西省'", "'甘肃省'", "'青海省'", "'宁夏回族自治区'",
                "'新疆维吾尔自治区'", "'香港特别行政区'", "'澳门特别行政区'", "'台湾省'");
    }

    @Test
    @DisplayName("productSum：jsonb 数组摊平求和表达式逐字锁定（双层 COALESCE 兜 0）")
    void jsonb数组求和() {
        assertThat(CrmReportSpec.productSum("products", "quantity")).isEqualTo(
                "COALESCE(SUM((SELECT COALESCE(SUM((item ->> 'quantity')::numeric), 0) "
                        + "FROM jsonb_array_elements(COALESCE(products, '[]'::jsonb)) item)), 0)");
    }

    @Test
    @DisplayName("orderProductsText：制表符分列/换行分产品，缺省值 productId/Name 空串、quantity/amount '0'")
    void 产品摊平文本() {
        assertThat(CrmReportSpec.orderProductsText()).isEqualTo(
                "(SELECT COALESCE(string_agg(COALESCE(item ->> 'productId', '') || chr(9) "
                        + "|| COALESCE(item ->> 'productName', '') || chr(9) "
                        + "|| COALESCE(item ->> 'quantity', '0') || chr(9) "
                        + "|| COALESCE(item ->> 'amount', '0'), chr(10)), '') "
                        + "FROM jsonb_array_elements(COALESCE(products, '[]'::jsonb)) item)");
    }

    @Test
    @DisplayName("orderProductsCategoryText：末尾多一列一级分类，找不到归「未分类」，两层 LEFT JOIN 取根")
    void 产品摊平文本带一级分类() {
        String sql = CrmReportSpec.orderProductsCategoryText();
        assertThat(sql).startsWith(
                "(SELECT COALESCE(string_agg(COALESCE(item ->> 'productId', '') || chr(9) "
                        + "|| COALESCE(item ->> 'productName', '') || chr(9) "
                        + "|| COALESCE(item ->> 'quantity', '0') || chr(9) "
                        + "|| COALESCE(item ->> 'amount', '0') || chr(9) || ");
        assertThat(sql).endsWith(", chr(10)), '') "
                + "FROM jsonb_array_elements(COALESCE(products, '[]'::jsonb)) item)");
        assertThat(sql).contains(
                "COALESCE((SELECT COALESCE(c2.category_name, c1.category_name, c.category_name) "
                        + "FROM fe_crm_product p "
                        + "JOIN fe_crm_product_category c ON c.id = p.category_id "
                        + "LEFT JOIN fe_crm_product_category c1 ON c1.id = c.parent_id "
                        + "LEFT JOIN fe_crm_product_category c2 ON c2.id = c1.parent_id "
                        + "WHERE p.product_no = item ->> 'productId' AND p.del_flag = '0' "
                        + "LIMIT 1), '未分类')");
    }
}