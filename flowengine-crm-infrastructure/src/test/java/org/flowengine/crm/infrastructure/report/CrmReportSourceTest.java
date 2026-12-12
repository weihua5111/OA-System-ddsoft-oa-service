package org.flowengine.crm.infrastructure.report;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmReportSource} 枚举契约锁定。
 *
 * <p>枚举名用业务名而不是表名（表名会随迁移变），19 个取数源一个不能少、顺序锁住。
 */
@Tag("dev")
@Tag("local")
@DisplayName("CrmReportSource 取数源枚举锁定")
class CrmReportSourceTest {

    @Test
    @DisplayName("19 个取数源枚举值与声明顺序逐字锁定（ATTENDANCE 为 #33② 异常考勤接线新增）")
    void 枚举值全集与顺序() {
        assertThat(CrmReportSource.values()).extracting(Enum::name).containsExactly(
                "LEAD", "CUSTOMER", "OPPORTUNITY", "ORDER", "PAYMENT", "PAYMENT_PLAN",
                "INVOICE", "FOLLOWUP", "TASK", "APPROVAL", "WORK_REPORT", "WORK_ORDER",
                "SMS_TASK", "EMAIL_TASK", "CALL_RECORD", "SMS_RECORD", "TARGET", "CONTACT",
                "ATTENDANCE");
    }

    @Test
    @DisplayName("valueOf 按业务名解析，未知名字抛 IllegalArgumentException")
    void valueOf语义() {
        assertThat(CrmReportSource.valueOf("PAYMENT_PLAN")).isEqualTo(CrmReportSource.PAYMENT_PLAN);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> CrmReportSource.valueOf("fe_crm_lead"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}