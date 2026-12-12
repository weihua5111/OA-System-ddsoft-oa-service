package org.flowengine.crm.infrastructure.persistence.converter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.flowengine.crm.infrastructure.persistence.converter.CrmConverterTestSupport.fillAllFields;
import static org.flowengine.crm.infrastructure.persistence.converter.CrmConverterTestSupport.get;
import static org.flowengine.crm.infrastructure.persistence.converter.CrmConverterTestSupport.instanceFields;

/**
 * CRM 全部 39 个手写转换器的 PO↔域模型往返等价锁定。
 *
 * <p>口径（先例：WorkflowPOConverterBatch10EquivalenceTest）：
 * <ul>
 *   <li>全字段填互不相同的样本值，PO→域→PO 与 域→PO→域 两个方向逐字段比对；</li>
 *   <li>两侧字段集差分（poOnly / domainOnly）按现状锁死，任何一侧新增/删除字段都会红；</li>
 *   <li>现状已丢失的字段（lost 集）锁定为「往返后为 null」——只报不修，修复时必须同步改这里；</li>
 *   <li>null 入参两侧同返回 null。</li>
 * </ul>
 *
 * <p>字段集不对称说明（有意设计）：
 * <ul>
 *   <li>FeCrmTaskPO 的 10 个 collab 投影列 + participantIds 不进域模型（仓储层派生写入，属有意设计）。</li>
 * </ul>
 *
 * <p>已修复（用户裁决 fix/b3-crm-conv）：
 * <ul>
 *   <li>#12 Customer/Lead/Opportunity/Order/Payment 五个转换器 toPO 原不回写 isTop
 *       （置顶标记在「读→改→写」链路静默丢失），现补回写，isTop 双向往返差分=0，
 *       移除这五个用例的 lostBoth("isTop") 锁定；</li>
 *   <li>#13 ApprovalFlow/BizChangeLog/CustomerOwnership 域模型原缺 updateTime（PO 有该列，
 *       往返必丢），现三个域模型补 updateTime 字段 + 转换器双向映射，移除这三个用例的
 *       poOnly("updateTime") 锁定，updateTime 双向往返相等。</li>
 * </ul>
 */
@DisplayName("CRM 39 转换器 PO↔域往返等价与字段集差分锁定")
@Tag("dev")
@Tag("local")
class CrmPoConverterRoundTripEquivalenceTest {

    private static final String CONV_PKG = "org.flowengine.crm.infrastructure.persistence.converter.";
    private static final String PO_PKG = "org.flowengine.crm.infrastructure.persistence.";
    private static final String DOM_PKG = "org.flowengine.crm.domain.entity.";

    /** 单个转换器的现状契约。 */
    static final class Case {
        final String convName;
        final Class<?> conv;
        final Class<?> po;
        final Class<?> dom;
        Set<String> poOnly = Set.of();
        Set<String> domOnly = Set.of();
        Set<String> lostForward = Set.of();
        Set<String> lostReverse = Set.of();

        Case(String convName) {
            this.convName = convName;
            try {
                this.conv = Class.forName(CONV_PKG + convName);
                this.po = Class.forName(PO_PKG + convName.replace("Converter", "PO"));
                this.dom = Class.forName(DOM_PKG + convName.replace("Converter", ""));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        }

        Case poOnly(String... names) {
            this.poOnly = new LinkedHashSet<>(Arrays.asList(names));
            this.lostForward = union(this.lostForward, this.poOnly);
            return this;
        }

        Case domOnly(String... names) {
            this.domOnly = new LinkedHashSet<>(Arrays.asList(names));
            return this;
        }

        /** toPO 漏拷贝的共享字段：正向与反向往返都丢。 */
        Case lostBoth(String... names) {
            Set<String> s = new LinkedHashSet<>(Arrays.asList(names));
            this.lostForward = union(this.lostForward, s);
            this.lostReverse = union(this.lostReverse, s);
            return this;
        }

        private static Set<String> union(Set<String> a, Set<String> b) {
            Set<String> out = new LinkedHashSet<>(a);
            out.addAll(b);
            return out;
        }

        Object toDomain(Object po) {
            return invoke("toDomain", po);
        }

        Object toPO(Object domain) {
            return invoke("toPO", domain);
        }

        private Object invoke(String method, Object arg) {
            try {
                Method m = conv.getMethod(method, arg == null ? paramType(method) : arg.getClass());
                return m.invoke(null, arg);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private Class<?> paramType(String method) {
            return method.equals("toDomain") ? po : dom;
        }

        Object newPo() {
            return newInstance(po);
        }

        Object newDomain() {
            return newInstance(dom);
        }

        private static Object newInstance(Class<?> c) {
            try {
                return c.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public String toString() {
            return convName;
        }
    }

    private static Case c(String name) {
        return new Case(name);
    }

    static Stream<Case> converters() {
        return Stream.of(
                c("FeCrmApprovalConverter"),
                c("FeCrmApprovalFlowConverter"),
                c("FeCrmBizChangeLogConverter"),
                c("FeCrmBlessingConfigConverter"),
                c("FeCrmBlessingHolidayConverter"),
                c("FeCrmCallRecordConverter"),
                c("FeCrmCampaignConverter"),
                c("FeCrmCampaignLogConverter"),
                c("FeCrmCompetitorConverter"),
                c("FeCrmContactConverter"),
                c("FeCrmCustomerCareConverter"),
                c("FeCrmCustomerConverter"),
                c("FeCrmCustomerOwnershipConverter"),
                c("FeCrmEmailTaskConverter"),
                c("FeCrmEmailTemplateConverter").domOnly("categoryName"),
                c("FeCrmExpenseConverter"),
                c("FeCrmExportRecordConverter"),
                c("FeCrmFollowupConverter"),
                c("FeCrmImportRecordConverter"),
                c("FeCrmInvoiceConverter").domOnly("orderOwnerName"),
                c("FeCrmLeadConverter"),
                c("FeCrmOpportunityConverter"),
                c("FeCrmOrderConverter").domOnly("paidAmount", "invoicedAmount"),
                c("FeCrmPaymentConverter").domOnly("orderAmount", "overdue", "overdueDays"),
                c("FeCrmPaymentPlanConverter").domOnly("unreceivedAmount", "overdueDays", "orderAmount", "orderOwnerName"),
                c("FeCrmProductCategoryConverter"),
                c("FeCrmProductConverter").domOnly("categoryName"),
                c("FeCrmRefundConverter"),
                c("FeCrmReimbursementConverter"),
                c("FeCrmScheduleConverter"),
                c("FeCrmSmsRecordConverter"),
                c("FeCrmSmsTaskConverter"),
                c("FeCrmSmsTemplateConverter").domOnly("categoryName"),
                c("FeCrmTargetConverter"),
                c("FeCrmTaskCommentConverter").domOnly("likeNum", "isZan", "replyChildren"),
                c("FeCrmTaskConverter").poOnly("collabStatus", "collabPriority", "collabCategory", "collabType",
                        "collabSource", "collabSourceId", "collabSourceStatus", "collabSourceUrl", "collabDelFlag",
                        "participantIds"),
                c("FeCrmTemplateCategoryConverter"),
                c("FeCrmWorkOrderConverter"),
                c("FeCrmWorkReportConverter"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    @DisplayName("正向：PO 全字段填值 → 域 → PO，逐字段相等，现状丢失字段锁定为 null")
    void 正向全字段往返等价(Case c) {
        Object po = c.newPo();
        fillAllFields(po);

        Object domain = c.toDomain(po);
        Object back = c.toPO(domain);

        for (Field f : instanceFields(c.po)) {
            Object expected = get(f, po);
            Object actual = get(f, back);
            if (c.lostForward.contains(f.getName())) {
                assertThat(actual).as("%s.%s 现状不往返（只报不修），修复后须更新 lost 集", c.convName, f.getName()).isNull();
            } else {
                assertThat(actual).as("%s.%s 正向往返", c.convName, f.getName()).isEqualTo(expected);
            }
        }
        // 域侧非持久化字段：toDomain 不应凭空造值
        for (Field f : instanceFields(c.dom)) {
            if (c.domOnly.contains(f.getName())) {
                assertThat(get(f, domain)).as("%s 域侧字段 %s 应保持默认 null", c.convName, f.getName()).isNull();
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    @DisplayName("反向：域全字段填值 → PO → 域，共享字段逐字段相等，域侧独有字段回默认值")
    void 反向全字段往返等价(Case c) {
        Object domain = c.newDomain();
        fillAllFields(domain);

        Object po = c.toPO(domain);
        Object back = c.toDomain(po);

        Set<String> poNames = fieldNames(c.po);
        for (Field f : instanceFields(c.dom)) {
            String name = f.getName();
            Object expected = get(f, domain);
            Object actual = get(f, back);
            if (c.domOnly.contains(name) || c.lostReverse.contains(name) || !poNames.contains(name)) {
                assertThat(actual).as("%s.%s 现状不往返（域侧独有或 toPO 漏拷贝），修复后须更新契约", c.convName, name).isNull();
            } else {
                assertThat(actual).as("%s.%s 反向往返", c.convName, name).isEqualTo(expected);
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    @DisplayName("字段集差分：PO 独有 / 域独有字段集与现状完全一致，增删字段即红")
    void 字段集差分现状锁定(Case c) {
        Set<String> poNames = fieldNames(c.po);
        Set<String> domNames = fieldNames(c.dom);

        Set<String> poOnly = new LinkedHashSet<>(poNames);
        poOnly.removeAll(domNames);
        Set<String> domOnly = new LinkedHashSet<>(domNames);
        domOnly.removeAll(poNames);

        assertThat(poOnly).as("%s PO 独有字段集", c.convName).containsExactlyInAnyOrderElementsOf(c.poOnly);
        assertThat(domOnly).as("%s 域独有字段集", c.convName).containsExactlyInAnyOrderElementsOf(c.domOnly);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("converters")
    @DisplayName("null 语义：toDomain(null) 与 toPO(null) 均返回 null")
    void null入参两侧返回null(Case c) {
        assertThat(c.toDomain(null)).as("%s.toDomain(null)", c.convName).isNull();
        assertThat(c.toPO(null)).as("%s.toPO(null)", c.convName).isNull();
    }

    private static Set<String> fieldNames(Class<?> type) {
        Set<String> names = new LinkedHashSet<>();
        for (Field f : instanceFields(type)) {
            names.add(f.getName());
        }
        return names;
    }

}