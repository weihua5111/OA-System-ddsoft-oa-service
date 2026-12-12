package org.flowengine.crm.infrastructure.report;

import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Condition;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.ReportField;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.Segment;
import org.flowengine.crm.infrastructure.report.CrmReportDefinition.SummaryItem;

import java.util.List;

/**
 * 报表定义的书写helper。
 *
 * <p>：39 张报表的定义里有大量重复的零件
 * （一个取数段、一个文本列、一个数值列、一个等值条件），
 * 每个都写全构造器会让定义表变成一堆括号噪音，评审时看不出哪张报表有什么区别。
 */
public final class CrmReportSpec {

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    public static final String NOT_DELETED = "0";

    /** 计数的聚合表达式 */
    public static final String COUNT_ONE = "COUNT(1)";

    private CrmReportSpec() {
    }

    /** 一个取数段 */
    public static Segment seg(CrmReportSource source) {
        return new Segment(source);
    }

    /** 文本列 */
    public static ReportField t(String key, String expression) {
        return ReportField.text(key, expression);
    }

    /** 数值列 */
    public static ReportField n(String key, String expression) {
        return ReportField.num(key, expression);
    }

    /** 等值条件 */
    public static Condition eq(String column, Object value) {
        return Condition.eq(column, value);
    }

    /** 计数摘要项 */
    public static SummaryItem cnt(String alias, String label) {
        return SummaryItem.of(alias, label, COUNT_ONE, null);
    }

    /** 求和摘要项 */
    public static SummaryItem sum(String alias, String label, String expression, String unit) {
        return SummaryItem.of(alias, label, "COALESCE(SUM(" + expression + "), 0)", unit);
    }

    /**
     * 创建人姓名。
     *
     * <p>线索 / 客户 / 商机 / 订单四张表只冗余了归属人姓名，没有创建人姓名，
     * 而报表的「创建人员」列要的是创建人 ——
     * 这里用关联子查询从 sys_user 取，create_by 是用户 id。
     */
    public static String creatorName(String table) {
        return "(SELECT u.nick_name FROM sys_user u WHERE u.del_flag = '" + NOT_DELETED
                + "' AND u.user_id = " + table + ".create_by)";
    }

    /**
     * 部门名称。
     *
     * <p>除客户表外，CRM 的业务表只冗余了部门 id，
     * 报表的「所在部门」列要的是部门名，这里用关联子查询从 sys_dept 取。
     */
    public static String deptName(String table) {
        return "(SELECT d.dept_name FROM sys_dept d WHERE d.del_flag = '" + NOT_DELETED
                + "' AND d.dept_id = " + table + ".dept_id)";
    }

    /**
     * 订单归属人姓名。
     *
     * <p>回款单 / 回款计划 / 发票只冗余了订单 id 与客户名，
     * 报表的「订单所属人员」列要的是订单的归属人，这里用关联子查询从订单表取。
     */
    public static String orderOwnerName(String table) {
        return "(SELECT o.owner_name FROM fe_crm_order o WHERE o.del_flag = '" + NOT_DELETED
                + "' AND o.id = " + table + ".order_id)";
    }

    /**
     * 订单关联产品的可读文本。
     *
     * <p>订单的 products 是 jsonb 数组，元素形如
     * {@code {"productId":"P001","productName":"智能产线设备套件","quantity":2,"amount":860000.00}}。
     * 报表的「关联产品」列要的是产品名，这里把数组里的产品名拼成一行。
     */
    public static String orderProducts(String table) {
        return "(SELECT COALESCE(string_agg(item ->> 'productName', '、'), '') "
                + "FROM jsonb_array_elements(COALESCE(" + table + ".products, '[]'::jsonb)) item)";
    }

    /**
     * 按月分组表达式。
     *
     * <p>月份在库里折一次，前端直接拿 yyyy-MM 当轴标签。
     */
    public static String monthOf(String column) {
        return "TO_CHAR(" + column + ", 'YYYY-MM')";
    }

    /**
     * 客户状态分组值的中文名。
     */
    public static String customerStatusName() {
        return "CASE status WHEN 'potential' THEN '潜在客户' WHEN 'following' THEN '跟进中' "
                + "WHEN 'active' THEN '成交客户' WHEN 'lost' THEN '已流失' ELSE '未填写' END";
    }

    /**
     * 客户星级分组值的中文名。
     */
    public static String customerLevelName() {
        return "CASE WHEN level IS NULL THEN '未填写' WHEN level = 1 THEN '一星' WHEN level = 2 THEN '二星' "
                + "WHEN level = 3 THEN '三星' WHEN level = 4 THEN '四星' WHEN level = 5 THEN '五星' "
                + "ELSE '未填写' END";
    }

    /**
     * 客户来源分组值的中文名。
     */
    public static String customerSourceName() {
        return "CASE source WHEN 'visit' THEN '拜访获取' WHEN 'phone' THEN '电话获取' "
                + "WHEN 'online' THEN '线上获取' WHEN 'referral' THEN '转介绍' WHEN 'exhibition' THEN '展会获取' "
                + "WHEN 'other' THEN '其它' ELSE '未填写' END";
    }

    /**
     * 商机来源列的中文名。
     *
     * <p>BP-09（V20261030_02__crm_opportunity_order_fields.sql）给 fe_crm_opportunity
     * 补上了 source 列，编码与线索 / 客户来源同一套
     * （visit / phone / online / referral / exhibition / other，迁移注释原文「口径同线索与客户来源」），
     * 所以翻译口径直接共用 {@link #customerSourceName()} —— 两处各写一份 CASE 迟早漂移。
     */
    public static String opportunitySourceName() {
        return customerSourceName();
    }

    /**
     * 中国省级行政区（34 个）。
     *
     * <p>：客户表只有省份没有国家列，
     * 《按国家分布》要按国家分组 —— 这里用「省份 → 国家」的推导口径：
     * 落在这 34 个省级行政区里的记为中国，省份为空的记为「未知」，
     * 其余值也记为「未知」（库里没有国家字段，无法判定它属于哪个国家）。
     */
    private static final List<String> CHINA_PROVINCES = List.of(
            "北京市", "天津市", "河北省", "山西省", "内蒙古自治区", "辽宁省", "吉林省", "黑龙江省",
            "上海市", "江苏省", "浙江省", "安徽省", "福建省", "江西省", "山东省", "河南省",
            "湖北省", "湖南省", "广东省", "广西壮族自治区", "海南省", "重庆市", "四川省", "贵州省",
            "云南省", "西藏自治区", "陕西省", "甘肃省", "青海省", "宁夏回族自治区",
            "新疆维吾尔自治区", "香港特别行政区", "澳门特别行政区", "台湾省");

    /**
     * 订单 jsonb 数组里某个键的合计。
     *
     * <p>：销售数量 / 销售金额藏在订单的 products jsonb 数组里，
     * 数组元素是对象，所以要先摊平再求和 ——
     * 这里用关联子查询在聚合里摊平（外层没有 GROUP BY，所以子查询引用行级列是合法的）。
     *
     * @param jsonField jsonb 数组列名
     * @param jsonKey 数组元素里的键
     */
    public static String productSum(String jsonField, String jsonKey) {
        return "COALESCE(SUM((SELECT COALESCE(SUM((item ->> '" + jsonKey + "')::numeric), 0) "
                + "FROM jsonb_array_elements(COALESCE(" + jsonField + ", '[]'::jsonb)) item)), 0)";
    }

    /**
     * 订单关联产品的摊平文本。
     *
     * <p>：一个订单可以关联多个产品，
     * 而 MyBatis-Plus 的条件构造器表达不了 FROM 上的展开（LATERAL / jsonb_array_elements），
     * 所以这里在 SQL 里把数组摊平成「制表符分隔的字段、换行分隔的产品」，
     * 由应用层按行按列拆开 —— 产品名里不会出现制表符与换行，所以这样拆是安全的。
     */
    public static String orderProductsText() {
        return "(SELECT COALESCE(string_agg(COALESCE(item ->> 'productId', '') || chr(9) "
                + "|| COALESCE(item ->> 'productName', '') || chr(9) "
                + "|| COALESCE(item ->> 'quantity', '0') || chr(9) "
                + "|| COALESCE(item ->> 'amount', '0'), chr(10)), '') "
                + "FROM jsonb_array_elements(COALESCE(products, '[]'::jsonb)) item)";
    }

    /**
     * 订单关联产品的摊平文本（带所属分类）。
     *
     * <p>：《按分类汇总》需要把每个产品归到它的一级分类。
     * 与 {@link #orderProductsText()} 的列布局相同，末尾多一列「一级分类名称」。
     *
     * <p>分类取一级：产品挂在分类树的第三级（智能产线设备套件 → 产线自动化 → 智能制造装备），
     * 按最细一级汇总会退化成「一行一个产品」。向上取到一级才是真正的汇总。
     */
    public static String orderProductsCategoryText() {
        return "(SELECT COALESCE(string_agg(COALESCE(item ->> 'productId', '') || chr(9) "
                + "|| COALESCE(item ->> 'productName', '') || chr(9) "
                + "|| COALESCE(item ->> 'quantity', '0') || chr(9) "
                + "|| COALESCE(item ->> 'amount', '0') || chr(9) "
                + "|| " + productCategoryName() + ", chr(10)), '') "
                + "FROM jsonb_array_elements(COALESCE(products, '[]'::jsonb)) item)";
    }

    /**
     * 产品所属的一级分类名称（找不到时归「未分类」）。
     *
     * <p>：分类树是自关联的，根在第一级。
     * 这里用两层 LEFT JOIN 直接取到根：产品挂在第三级时 c2 是一级，
     * 挂在第二级时 c2 为空、退到 c1，挂在第一级时 c1 也为空、退到 c。
     * 产品在主数据里找不到、或没挂分类时归「未分类」——
     * 归类到「未分类」是一句实话，归到某个具体分类才是编的。
     */
    private static String productCategoryName() {
        return "COALESCE((SELECT COALESCE(c2.category_name, c1.category_name, c.category_name) "
                + "FROM fe_crm_product p "
                + "JOIN fe_crm_product_category c ON c.id = p.category_id "
                + "LEFT JOIN fe_crm_product_category c1 ON c1.id = c.parent_id "
                + "LEFT JOIN fe_crm_product_category c2 ON c2.id = c1.parent_id "
                + "WHERE p.product_no = item ->> 'productId' AND p.del_flag = '0' "
                + "LIMIT 1), '未分类')";
    }

    /**
     * 省份推导国家的分组表达式。
     */
    public static String countryOfProvince() {        StringBuilder sql = new StringBuilder("CASE WHEN province IS NULL OR province = '' THEN '未知' WHEN province IN (");
        for (int index = 0; index < CHINA_PROVINCES.size(); index++) {
            if (index > 0) {
                sql.append(", ");
            }
            sql.append('\'').append(CHINA_PROVINCES.get(index)).append('\'');
        }
        sql.append(") THEN '中国' ELSE '未知' END");
        return sql.toString();
    }
}
