package org.flowengine.hr.application.payroll.support;

import org.flowengine.common.json.config.JacksonConfig;
import org.flowengine.hr.application.core.cmd.HrTransferCmd;
import org.flowengine.hr.application.payroll.cmd.HrPayrollPayCmd;
import org.flowengine.hr.application.payroll.cmd.HrSalaryStructureCmd;
import org.flowengine.hr.application.payroll.vo.HrPayrollDetailVo;
import org.flowengine.hr.application.payroll.vo.HrPayrollRunVo;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261117-chenweihua B2-T5：JsonBlock 桥接往返单测（应用 ObjectMapper——JacksonConfig
 * jackson3JavaTimeCustomizer 同一构建口径，含 Number→String/java.time 全局模块，非裸 mapper）。
 * 钉住：出参 JSON String 字段嵌入对象/数组（非字符串）；入参对象/数组收敛 compact 文本；
 * null/blank/已是字符串三态守卫；非法 JSON 出参降级字符串不炸整条响应；实体/VO/Cmd 三层全覆盖。
 */
@Tag("dev")
class JsonBlockRoundTripTest {

    private static JsonMapper mapper;

    @BeforeAll
    static void buildApplicationMapper() {
        // 应用口径：Spring Boot 4 HTTP 用 Jackson 3 JsonMapper，JacksonConfig 定制器注入全局模块
        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jackson3JavaTimeCustomizer().customize(builder);
        mapper = builder.build();
    }

    private HrPayrollRun run(String scopeDeptIds, String voucher) {
        HrPayrollRun run = new HrPayrollRun();
        run.setId(1234567890123456789L);
        run.setMonth("2026-11");
        run.setScopeDeptIds(scopeDeptIds);
        run.setStatus("draft");
        run.setVoucher(voucher);
        run.setRevision(0);
        return run;
    }

    @Test
    void 出参_实体scopeDeptIds嵌入数组且id字符串防精度丢失() {
        JsonNode node = mapper.readTree(mapper.writeValueAsString(run("[\"101\",\"102\"]", null)));
        assertTrue(node.get("scopeDeptIds").isArray(), "JSON 整块出参必须是数组非字符串");
        assertEquals("101", node.get("scopeDeptIds").get(0).asText());
        assertTrue(node.get("id").isString(), "雪花 id 字符串出参（NumberAsStringSerializer 全局口径）");
        assertEquals("1234567890123456789", node.get("id").asText());
        assertTrue(node.get("voucher").isNull(), "null 整块出参 JSON null");
    }

    @Test
    void 出参_明细taxProcess对象items数组嵌入() {
        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setId(1L);
        detail.setRunId(2L);
        detail.setUserId(3L);
        detail.setNet(new BigDecimal("10577.50"));
        detail.setTaxProcess("{\"cumulativeIncome\":13000,\"rate\":0.03}");
        detail.setItems("[{\"name\":\"基本工资\",\"amount\":10000,\"source\":\"定薪版本9\"}]");
        JsonNode node = mapper.readTree(mapper.writeValueAsString(detail));
        assertTrue(node.get("taxProcess").isObject(), "taxProcess 出参必须是对象");
        assertEquals(13000, node.get("taxProcess").get("cumulativeIncome").asInt());
        assertTrue(node.get("items").isArray(), "items 出参必须是数组");
        assertEquals("基本工资", node.get("items").get(0).get("name").asText());
    }

    @Test
    void 出参_三态守卫_null与blank落null_非法JSON降级字符串() {
        JsonNode blank = mapper.readTree(mapper.writeValueAsString(run("", "  ")));
        assertTrue(blank.get("scopeDeptIds").isNull(), "空串不是合法 JSON，必须 writeNull 防残缺响应");
        assertTrue(blank.get("voucher").isNull());
        JsonNode dirty = mapper.readTree(mapper.writeValueAsString(run("not-json", "[1,]")));
        assertTrue(dirty.get("scopeDeptIds").isString(), "非法 JSON 降级普通字符串，不炸整条响应");
        assertEquals("not-json", dirty.get("scopeDeptIds").asText());
        assertTrue(dirty.get("voucher").isString(), "残缺 JSON（[1,]）逐 token 校验必须拦截");
    }

    @Test
    void 入参_Cmd对象数组收敛compact文本() {
        HrSalaryStructureCmd cmd = mapper.readValue(
                "{\"name\":\"标准\",\"scope\":\"非销售\",\"itemIds\":[ 101, 102 ]}", HrSalaryStructureCmd.class);
        assertEquals("[101,102]", cmd.getItemIds(), "数组入参收敛 compact JSON 文本（去空白）");
        HrTransferCmd transfer = mapper.readValue(
                "{\"types\":[\"dept\",\"salary\"],\"before\":{ \"deptId\": 1, \"salary\": 10000 },\"after\":{\"deptId\":2}}",
                HrTransferCmd.class);
        assertEquals("[\"dept\",\"salary\"]", transfer.getTypes());
        assertEquals("{\"deptId\":1,\"salary\":10000}", transfer.getBefore(), "对象入参 compact 落库");
        assertEquals("{\"deptId\":2}", transfer.getAfter());
    }

    @Test
    void 入参_三态守卫_字符串透传null落null() {
        HrSalaryStructureCmd textual = mapper.readValue(
                "{\"itemIds\":\"[101,102]\"}", HrSalaryStructureCmd.class);
        assertEquals("[101,102]", textual.getItemIds(), "已是字符串原样透传，不二次包引号");
        HrSalaryStructureCmd nullCase = mapper.readValue(
                "{\"itemIds\":null}", HrSalaryStructureCmd.class);
        assertNull(nullCase.getItemIds(), "JSON null 落 null");
        HrPayrollPayCmd pay = mapper.readValue(
                "{\"paidTime\":\"2026-11-30 10:00\",\"voucher\":[{\"name\":\"回单.pdf\",\"url\":\"/oss/1\"}]}",
                HrPayrollPayCmd.class);
        assertEquals("[{\"name\":\"回单.pdf\",\"url\":\"/oss/1\"}]", pay.getVoucher());
    }

    @Test
    void 往返_实体序列化再反序列化整块闭合() {
        HrPayrollRun origin = run("[\"101\",\"102\"]", "[{\"name\":\"回单.pdf\",\"url\":\"/oss/1\"}]");
        String json = mapper.writeValueAsString(origin);
        HrPayrollRun back = mapper.readValue(json, HrPayrollRun.class);
        assertEquals("[\"101\",\"102\"]", back.getScopeDeptIds(), "出参嵌入数组→入参收敛 compact，往返恒等");
        assertEquals(origin.getVoucher(), back.getVoucher());
        assertEquals(origin.getId(), back.getId(), "字符串 id 反序列化回 Long 不丢精度");
        assertEquals("2026-11", back.getMonth());
    }

    @Test
    void 出参_VO整块字段同样嵌入非字符串() {
        HrPayrollRunVo runVo = HrPayrollRunVo.from(run("[\"101\"]", null));
        JsonNode runNode = mapper.readTree(mapper.writeValueAsString(runVo));
        assertTrue(runNode.get("scopeDeptIds").isArray(), "VO 出参桥接（page/detail 端点实际出参层）");
        assertEquals("", runNode.get("paidTime").asText(), "未发放 paidTime 空串互映射不受桥接影响");

        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setId(1L);
        detail.setTaxProcess("{\"rate\":0.03}");
        detail.setItems("[]");
        JsonNode detailNode = mapper.readTree(mapper.writeValueAsString(HrPayrollDetailVo.from(detail)));
        assertTrue(detailNode.get("taxProcess").isObject());
        assertTrue(detailNode.get("items").isArray());
        assertFalse(detailNode.get("receiptTime").isNull(), "未签收 receiptTime 空串互映射");
    }
}