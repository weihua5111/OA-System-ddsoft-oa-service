package org.flowengine.workai.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.flowengine.workai.domain.model.ai.AiModels.AclRule;
import org.flowengine.workai.domain.service.AiRules;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

@Tag("local")
class AiRulesTest {

    @Test
    void aclDefaultsToDenyAndDenyWins() {
        AclRule allowAll = new AclRule(1L, "ALL", "", "workflow.todo.list", "ALLOW", "");
        AclRule denyUser = new AclRule(2L, "USER", "100", "*", "DENY", "");
        AclRule allowRole = new AclRule(3L, "ROLE", "9", "*", "ALLOW", "");

        // 无规则默认拒绝
        assertFalse(AiRules.aclAllowed(false, List.of(), "workflow.todo.list", 100L, 5L, Set.of(9L)));
        // 管理员放行
        assertTrue(AiRules.aclAllowed(true, List.of(), "anything", 100L, 5L, Set.of()));
        // 全员允许
        assertTrue(AiRules.aclAllowed(false, List.of(allowAll), "workflow.todo.list", 200L, 5L, Set.of()));
        // 工具编码不匹配（规则只授权了具体工具）
        assertFalse(AiRules.aclAllowed(false, List.of(allowAll), "notice.send", 200L, 5L, Set.of()));
        // DENY 优先于 ALLOW（同用户既被全员放行又被单独拒绝）
        assertFalse(AiRules.aclAllowed(false, List.of(allowAll, denyUser), "workflow.todo.list", 100L, 5L, Set.of()));
        // 角色授权
        assertTrue(AiRules.aclAllowed(false, List.of(allowRole), "notice.send", 300L, 5L, Set.of(9L)));
        assertFalse(AiRules.aclAllowed(false, List.of(allowRole), "notice.send", 300L, 5L, Set.of(8L)));
        // 部门授权
        AclRule deptRule = new AclRule(4L, "DEPT", "5", "*", "ALLOW", "");
        assertTrue(AiRules.aclAllowed(false, List.of(deptRule), "notice.send", 300L, 5L, Set.of()));
        assertFalse(AiRules.aclAllowed(false, List.of(deptRule), "notice.send", 300L, 6L, Set.of()));
    }

    @Test
    void templateAndCondition() {
        Map<String, Object> vars = Map.of("last", "张三的待办有 3 条", "name", "张三");
        assertEquals("你好 张三，问题：请假流程？", AiRules.renderTemplate("你好 {{name}}，问题：{{input}}？", "请假流程", vars));
        assertEquals("张三的待办有 3 条", AiRules.renderTemplate("{{ vars.last }}", "x", vars));
        assertEquals("", AiRules.renderTemplate("{{missing}}", "x", vars));
        assertTrue(AiRules.evalCondition("{{input}} contains '请假'", "我要请假", vars));
        assertFalse(AiRules.evalCondition("{{input}} not contains '请假'", "我要请假", vars));
        assertTrue(AiRules.evalCondition("{{name}} == '张三'", "x", vars));
        assertFalse(AiRules.evalCondition("{{name}} != '张三'", "x", vars));
        assertTrue(AiRules.evalCondition("{{last}}", "x", vars));
        assertFalse(AiRules.evalCondition("", "x", vars));
    }

    @Test
    void placeholdersAndChunks() {
        assertEquals(List.of("name", "input", "vars.k"), AiRules.extractPlaceholders("{{name}} 与 {{ input }} 和 {{vars.k}}"));
        String raw = "第一条规则。".repeat(80);
        List<String> chunks = AiRules.splitChunks(raw, 200, 40);
        assertTrue(chunks.size() >= 2);
        assertTrue(chunks.stream().allMatch(c -> c.length() <= 201));
        // 重叠保证相邻块有公共上下文
        String longText = "abcdefghij".repeat(100);
        List<String> pieces = AiRules.splitChunks(longText, 200, 40);
        assertTrue(pieces.size() > 2);
        assertTrue(pieces.get(0).length() <= 200);
    }

    @Test
    void keywordScoreAndCosine() {
        double hit = AiRules.keywordScore("年假怎么申请", "员工申请年假需提前三天在 OA 提交申请");
        double miss = AiRules.keywordScore("年假怎么申请", "报销发票需要上传扫描件");
        assertTrue(hit > 0);
        assertTrue(hit > miss);
        assertEquals(1.0, AiRules.cosine(List.of(1f, 0f, 1f), List.of(2f, 0f, 2f)), 1e-6);
        assertEquals(0.0, AiRules.cosine(List.of(1f, 0f), List.of(0f, 1f)), 1e-6);
    }

    @Test
    void maskDigestAndCost() {
        assertEquals("手机 138****5678", AiRules.maskSensitive("手机 13812345678"));
        assertTrue(AiRules.maskSensitive("邮箱 zhang.san@example.com").contains("***@example.com"));
        assertFalse(AiRules.maskSensitive("身份证 440106199001011234").contains("199001011234"));
        assertEquals(32, AiRules.digest("abc").length());
        assertEquals(32, AiRules.digest("abc").length());
        assertEquals(AiRules.digest("abc"), AiRules.digest("abc"));
        BigDecimal cost = AiRules.estimateCost(new BigDecimal("0.002"), new BigDecimal("0.006"), 1000, 500);
        assertEquals(new BigDecimal("0.005000"), cost);
        assertTrue(AiRules.isValidCapabilityCode("workflow.todo.list"));
        assertFalse(AiRules.isValidCapabilityCode("1bad code"));
    }
}