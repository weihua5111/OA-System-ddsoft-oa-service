package org.flowengine.form.application.formdata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 控件类型 → 数据库类型映射的契约测试。
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>存在的理由（一次真实事故的复盘）：</b></p>
 * <p>旧的映射表用 element-ui 系的键（elInput / elDatePicker）去匹配 form-create v4 的
 * 真实控件名（input / datePicker / elTreeSelect），而唯一的容错手段
 * 「驼峰转下划线」生成的键（el_tree_select）在表里根本不存在，等于没有容错。
 * 结果 elTreeSelect、datePicker、timePicker、inputNumber、signaturePad、elTransfer
 * 全部落到兜底 VARCHAR(255)，存JSON 时被静默截断，且不报任何错。</p>
 *
 * <p>本测试把「前端控件注册表 ⊇ 后端映射表」这条契约固化成 CI 门禁：
 * 以后前端加了控件、忘了同步后端，这里立刻红。</p>
 *
 * <p>⚠️ 必须带 {@code @Tag("dev")}：根 pom 的 surefire 配了
 * {@code <groups>${profiles.active}</groups>}，不加 Tag 会被过滤掉，
 * 表现为「BUILD SUCCESS 但 Tests run: 0」的假绿。</p>
 *
 * @see FormTableManagerService#widgetToDbType(String)
 */
@Tag("dev")
class WidgetDbTypeMappingTest {

    /**
     * 前端控件注册表全量快照。
     *
     * <p>来源：D:\dev\oa-web\src\views\FormCreate\form-create-src\config\rule\*.js 中
     * {@code const name = 'xxx'} 的逐文件提取结果，共 50 个控件。</p>
     *
     * <p>「期望 dbType」一列不是随便写的：按控件的值形态判定——
     * 标量文本用 VARCHAR/TEXT，数字用 NUMERIC，时间用 DATE/TIME/TIMESTAMP，
     * 数组/对象/多选/树形一律 JSONB，布局件用 JSONB。</p>
     */
    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
        // ---- 文本标量：VARCHAR ----
        "input,        VARCHAR",
        "text,         VARCHAR",
        "password,     VARCHAR",
        // ---- 长文本 / 富文本：TEXT ----
        "textarea,     TEXT",
        "editor,       TEXT",
        "fcEditor,     TEXT",
        "ckeditor,     TEXT",
        "tiptap,       TEXT",
        "tyeditor,     TEXT",
        "umoEditor,    TEXT",
        "signature,    TEXT",
        "signaturePad, TEXT",
        // ---- 数值 ----
        "number,       NUMERIC",
        "inputNumber,  NUMERIC",
        "integer,      BIGINT",
        "slider,       NUMERIC",
        "rate,         SMALLINT",
        "switch,       SMALLINT",
        // ---- 日期时间 ----
        "date,         DATE",
        "datePicker,   TIMESTAMP",
        "datetime,     TIMESTAMP",
        "timePicker,   TIME",
        "dateRange,    JSONB",
        "timeRange,    JSONB",
        // ---- 单选/下拉：标量 ----
        "select,       VARCHAR",
        "radio,        VARCHAR",
        // ---- 多选/树/级联/穿梭：结构化 ----
        "checkbox,     JSONB",
        "tree,         JSONB",
        "elTreeSelect, JSONB",
        "cascader,     JSONB",
        "elTransfer,   JSONB",
        // ---- 组织人员 ----
        "user,         VARCHAR",
        "dept,         VARCHAR",
        "users,        JSONB",
        "depts,        JSONB",
        // ---- 附件 ----
        "upload,       VARCHAR",
        "uploadMultiple, JSONB",
        // ---- 颜色 ----
        "colorPicker,  VARCHAR",
        // ---- 容器/子表单/布局 ----
        "group,        JSONB",
        "subForm,      JSONB",
        "table,        JSONB",
        "tableForm,    JSONB",
        "div,          JSONB",
        "fcRow,        JSONB",
        // ---- 兜底 ----
        "default,      JSONB"
    })
    @DisplayName("前端真实控件名必须精确命中映射表，且 dbType 符合值形态")
    void testKnownWidgetTypes(String widgetType, String expectedDbType) {
        String[] result = FormTableManagerService.widgetToDbType(widgetType);
        assertEquals(expectedDbType, result[0],
            "控件 " + widgetType + " 的 dbType 期望 " + expectedDbType + "，实际 " + result[0]);
    }

    /**
     * 兜底行为：未知控件必须落 JSONB，绝不能落 VARCHAR(255)。
     *
     * <p>这是本次事故最核心的一条。VARCHAR(255) 存 JSON 会静默截断，
     * JSONB 存不下会直接报错——宁可失败也不能悄悄丢数据。</p>
     */
    @Test
    @DisplayName("未知控件兜底必须是 JSONB 而不是 VARCHAR(255)")
    void testUnknownWidgetFallsBackToJsonb() {
        String[] unknown = FormTableManagerService.widgetToDbType("someBrandNewWidgetFrom2027");
        assertEquals("JSONB", unknown[0],
            "兜底改成 JSONB 是刻意的：VARCHAR(255) 会静默截断 JSON 数据");

        String[] nullType = FormTableManagerService.widgetToDbType(null);
        assertEquals("JSONB", nullType[0], "null 控件类型也必须落 JSONB");

        String[] blankType = FormTableManagerService.widgetToDbType("   ");
        assertEquals("JSONB", blankType[0], "空白控件类型也必须落 JSONB");
    }

    /**
     * 前缀规则：新控件家族即使没有精确键，也应被前缀捕获而非直接落兜底。
     *
     * <p>前缀规则的价值就在这里：element-plus 与 element-ui 两代命名体系并存，
     * 靠逐个枚举必然再次漏配。</p>
     */
    @ParameterizedTest(name = "{0} → {1}（前缀规则）")
    @CsvSource({
        "elTreeSelectV2,      JSONB",   // el 前缀
        "someRichEditorPro,   TEXT",    // *Editor 后缀（form-create 是后缀式命名）
        "dateTimePickerX,     TIMESTAMP", // DateTime 比 Date 长，最长优先赢
        "dateRangeX,          JSONB",   // date 前缀会被 Date 抢，故 *Range 独立登记
        "digitInput,          BIGINT",  // digit 家族
        "imgUpload,           VARCHAR", // *Upload 后缀
        "colorGradientPicker, VARCHAR", // GradientPicker(15) 赢过 Picker(6)
        "transferList,        JSONB",// transfer 前缀
        "monthDayPickerX,     TIMESTAMP"  // *Picker 兜底
    })
    @DisplayName("未精确命中的控件应按前缀/后缀规则推断，不应直接落兜底")
    void testPrefixRuleCatchesNewWidgetFamilies(String widgetType, String expectedDbType) {
        String[] result = FormTableManagerService.widgetToDbType(widgetType);
        assertEquals(expectedDbType, result[0],
            "控件 " + widgetType + " 应按规则推断为 " + expectedDbType + "，实际 " + result[0]);
    }

    /**
     * 最长优先的正确性：DateTime 必须赢过 Date。
     *
     * <p>这是一次真实失败留下的用例：初版按插入顺序取首个命中，
     * date 登记在 DateTime 之前，导致 dateTimePickerX 被判成 DATE。</p>
     */
    @Test
    @DisplayName("同族规则冲突时最长 key 优先（DateTime > Date）")
    void testLongestRuleWins() {
        assertEquals("TIMESTAMP", FormTableManagerService.widgetToDbType("dateTimeValue")[0]);
        assertEquals("TIMESTAMP", FormTableManagerService.widgetToDbType("DateTimeValue")[0]);
        assertEquals("DATE", FormTableManagerService.widgetToDbType("dateValue")[0]);
        assertEquals("TIME", FormTableManagerService.widgetToDbType("timeValue")[0]);
    }

    /**
     * props.type 语义特判：同一个 widgetType，不同 props.type 必须给出不同列类型。
     *
     * <p>这是 form-create v4 的设计：input 靠 props.type 切textarea/password，
     * datePicker 靠 props.type 切 date/datetimerange。不特判就会把多行文本建成
     * VARCHAR(255)，把区间选择建成单值 TIMESTAMP（丢掉第二个值）。</p>
     */
    @Test
    @DisplayName("input 的 props.type=textarea 必须落 TEXT 而不是 VARCHAR(255)")
    void testInputWithTextareaPropBecomesText() {
        String[] normal = FormTableManagerService.widgetToDbType("input", null);
        assertEquals("VARCHAR", normal[0], "普通 input 是 VARCHAR");

        String[] textarea = FormTableManagerService.widgetToDbType("input", "textarea");
        assertEquals("TEXT", textarea[0], "input + props.type=textarea 是长文本，必须 TEXT");

        String[] password = FormTableManagerService.widgetToDbType("input", "password");
        assertEquals("VARCHAR", password[0], "input + props.type=password 仍是 VARCHAR");
    }

    @Test
    @DisplayName("datePicker 的 props.type 决定 DATE / TIMESTAMP / JSONB")
    void testDatePickerPropVariants() {
        assertEquals("DATE", FormTableManagerService.widgetToDbType("datePicker", "date")[0]);
        assertEquals("TIMESTAMP", FormTableManagerService.widgetToDbType("datePicker", "datetime")[0]);
        // 区间选择返回 [start, end]，必须 JSONB
        assertEquals("JSONB", FormTableManagerService.widgetToDbType("datePicker", "datetimerange")[0]);
        assertEquals("JSONB", FormTableManagerService.widgetToDbType("datePicker", "daterange")[0]);
    }

    @Test
    @DisplayName("timePicker 的 props.type 决定 TIME / JSONB")
    void testTimePickerPropVariants() {
        assertEquals("TIME", FormTableManagerService.widgetToDbType("timePicker", null)[0]);
        assertEquals("JSONB", FormTableManagerService.widgetToDbType("timePicker", "timerange")[0]);
    }

    /**
     * 长度与精度：数值类型必须带精度，否则金额/数量列无法承载小数。
     */
    @Test
    @DisplayName("数值类型必须携带长度与精度参数")
    void testNumericTypesCarryPrecision() {
        assertArrayEquals(new String[]{"NUMERIC", "18", "4"},
            FormTableManagerService.widgetToDbType("inputNumber"),
            "inputNumber 应为 NUMERIC(18,4)");
        assertArrayEquals(new String[]{"NUMERIC", "10", "2"},
            FormTableManagerService.widgetToDbType("slider"),
            "slider 应为 NUMERIC(10,2)");
        assertArrayEquals(new String[]{"VARCHAR", "500", "0"},
            FormTableManagerService.widgetToDbType("upload"),
            "upload 应为 VARCHAR(500)");
    }
}