package org.flowengine.filemanager.application.filemanager.service.office.quire;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 组件类型 ↔ 列类型/值口径单测（B 线 T0-11/T0-12 验收）。
 *
 * <p>重点覆盖「转换失败写 NULL 不炸整批」：契约允许单字段脏值，但物理列写不进去时必须降级。</p>
 */
@Tag("local")
class OaQuireValueCodecTest {

    @Test
    void 类型映射与契约一致() {
        assertThat(OaQuireValueCodec.columnName("fld_a1b2c3")).isEqualTo("f_fld_a1b2c3");
        assertThat(OaQuireValueCodec.dbType("oaText")).isEqualTo("VARCHAR");
        assertThat(OaQuireValueCodec.dbType("oaTextarea")).isEqualTo("TEXT");
        assertThat(OaQuireValueCodec.dbType("oaSwitch")).isEqualTo("SMALLINT");
        assertThat(OaQuireValueCodec.dbType("oaDate")).isEqualTo("DATE");
        assertThat(OaQuireValueCodec.dbType("oaDateTime")).isEqualTo("TIMESTAMP");
        assertThat(OaQuireValueCodec.dbLength("oaText")).isEqualTo(512);
        assertThat(OaQuireValueCodec.dbLength("oaImage")).isEqualTo(1024);
        assertThat(OaQuireValueCodec.dbLength("oaTextarea")).isNull();
        assertThat(OaQuireValueCodec.widgetType("oaSignature")).isEqualTo("upload");
        assertThat(OaQuireValueCodec.widgetType("oaCheckboxGroup")).isEqualTo("checkbox");
    }

    @Test
    void 开关兼容布尔数字文本() {
        assertThat(OaQuireValueCodec.toColumnValue("oaSwitch", Boolean.TRUE, "f")).isEqualTo((short) 1);
        assertThat(OaQuireValueCodec.toColumnValue("oaSwitch", 0, "f")).isEqualTo((short) 0);
        assertThat(OaQuireValueCodec.toColumnValue("oaSwitch", "true", "f")).isEqualTo((short) 1);
        assertThat(OaQuireValueCodec.toColumnValue("oaSwitch", "off", "f")).isEqualTo((short) 0);
        assertThat(OaQuireValueCodec.toColumnValue("oaSwitch", "maybe", "f")).isNull();
    }

    @Test
    void 日期时间兼容常见前端格式() {
        assertThat(OaQuireValueCodec.toColumnValue("oaDate", "2026-1-5", "f"))
                .isEqualTo(LocalDate.of(2026, 1, 5));
        assertThat(OaQuireValueCodec.toColumnValue("oaDate", "2026/11/11", "f"))
                .isEqualTo(LocalDate.of(2026, 11, 11));
        assertThat(OaQuireValueCodec.toColumnValue("oaDateTime", "2026-11-11 09:30", "f"))
                .isEqualTo(LocalDateTime.of(2026, 11, 11, 9, 30));
        assertThat(OaQuireValueCodec.toColumnValue("oaDateTime", "2026-11-11T09:30:00", "f"))
                .isEqualTo(LocalDateTime.of(2026, 11, 11, 9, 30));
        assertThat(OaQuireValueCodec.toColumnValue("oaDateTime", "2026-11-11T09:30:00+08:00", "f"))
                .isEqualTo(LocalDateTime.of(2026, 11, 11, 9, 30));
        assertThat(OaQuireValueCodec.toColumnValue("oaDateTime", "2026-11-11", "f"))
                .isEqualTo(LocalDateTime.of(2026, 11, 11, 0, 0));
        assertThat(OaQuireValueCodec.toColumnValue("oaDate", "不是日期", "f")).isNull();
    }

    @Test
    void 时间统一成HHmm() {
        assertThat(OaQuireValueCodec.toColumnValue("oaTime", "9:05", "f")).isEqualTo("09:05");
        assertThat(OaQuireValueCodec.toColumnValue("oaTime", "23:59:59", "f")).isEqualTo("23:59:59");
    }

    @Test
    void 多选与区间序列化成JSON() {
        assertThat(OaQuireValueCodec.toColumnValue("oaCheckboxGroup", List.of("a", "b"), "f"))
                .isEqualTo("[\"a\",\"b\"]");
        assertThat((String) OaQuireValueCodec.toColumnValue("oaDateRange",
                Map.of("start", "2026-11-11", "end", "2026-11-12"), "f"))
                .contains("\"start\":\"2026-11-11\"");
    }

    @Test
    void 超长VARCHAR写NULL而不是炸整批() {
        String tooLong = "x".repeat(513);
        assertThat(OaQuireValueCodec.toColumnValue("oaText", tooLong, "f")).isNull();
        // TEXT 列不受 VARCHAR 长度约束
        assertThat(OaQuireValueCodec.toColumnValue("oaTextarea", tooLong, "f")).isEqualTo(tooLong);
    }
}
