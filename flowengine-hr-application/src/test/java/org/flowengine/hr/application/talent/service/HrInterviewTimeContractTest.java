package org.flowengine.hr.application.talent.service;

import org.flowengine.common.json.config.JacksonConfig;
import org.flowengine.hr.application.talent.cmd.HrInterviewCmd;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261117-chenweihua：B3-T3 修复轮 R1 契约别名钉死——talent.ts HrInterview 契约键是 time，
 * 实体/Cmd 字段名 interviewTime（time 为 SQL 类型名映射列），@JsonProperty("time") 对齐出入参。
 * 应用 ObjectMapper 口径（JacksonConfig jackson3JavaTimeCustomizer 同一构建，照 B2
 * JsonBlockRoundTripTest 先例，非裸 mapper）：出参含 time 键不含 interviewTime；
 * 入参 time 映射 interviewTime；实体序列化→反序列化往返闭合。删注解本用例必红。
 */
@Tag("dev")
class HrInterviewTimeContractTest {

    private static JsonMapper mapper;

    @BeforeAll
    static void buildApplicationMapper() {
        // 应用口径：Spring Boot 4 HTTP 用 Jackson 3 JsonMapper，JacksonConfig 定制器注入全局模块
        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jackson3JavaTimeCustomizer().customize(builder);
        mapper = builder.build();
    }

    private HrInterview interview() {
        HrInterview interview = new HrInterview();
        interview.setId(600L);
        interview.setCandidateId(400L);
        interview.setPostingId(300L);
        interview.setRound(1);
        interview.setInterviewerId(1001L);
        interview.setInterviewTime(LocalDateTime.of(2026, 11, 17, 14, 30, 0));
        interview.setLocation("总部会议室");
        interview.setStatus("scheduled");
        interview.setScores("[]");
        interview.setComment("");
        interview.setRevision(0);
        return interview;
    }

    @Test
    void 出参_实体序列化含time键_不含interviewTime() {
        JsonNode node = mapper.readTree(mapper.writeValueAsString(interview()));
        assertTrue(node.has("time"), "契约键 time 必须出参（talent.ts HrInterview.time）");
        assertFalse(node.has("interviewTime"), "内部字段名不得泄漏到契约出参");
        assertEquals("2026-11-17 14:30:00", node.get("time").asText(), "yyyy-MM-dd HH:mm:ss 全局格式");
    }

    @Test
    void 入参_Cmd的time键映射interviewTime_空串null三态() {
        HrInterviewCmd cmd = mapper.readValue("{\"time\":\"2026-11-17 14:30\"}", HrInterviewCmd.class);
        assertEquals("2026-11-17 14:30", cmd.getInterviewTime(), "前端提交 time 键必须落 interviewTime（否则排期门误拒）");
        HrInterviewCmd blank = mapper.readValue("{\"time\":\"\"}", HrInterviewCmd.class);
        assertEquals("", blank.getInterviewTime(), "空串透传（空串↔null 互映射归服务层）");
        HrInterviewCmd missing = mapper.readValue("{\"location\":\"线上面试\"}", HrInterviewCmd.class);
        assertNull(missing.getInterviewTime(), "缺键落 null 不炸");
    }

    @Test
    void 往返_实体序列化再反序列化time闭合() {
        HrInterview origin = interview();
        HrInterview back = mapper.readValue(mapper.writeValueAsString(origin), HrInterview.class);
        assertEquals(origin.getInterviewTime(), back.getInterviewTime(), "time 出参→入参往返恒等");
        assertEquals(origin.getId(), back.getId());
        assertEquals("总部会议室", back.getLocation());
    }
}
