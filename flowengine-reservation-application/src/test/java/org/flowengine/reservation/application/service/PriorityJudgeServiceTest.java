package org.flowengine.reservation.application.service;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvTicketPrioRule;
import org.flowengine.reservation.domain.enums.PriorityEnum;
import org.flowengine.reservation.domain.repository.FeRsvTicketPrioRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 优先级自动判定测试。
 * 20261007-chenweihua：本类的判定结果直接决定走哪档 SLA，
 * 判错一档的后果是按宽松时限处理真实紧急事件，所以边界必须逐条钉住。
 */
@Tag("dev")
@DisplayName("工单优先级自动判定")
class PriorityJudgeServiceTest {

    private PriorityJudgeService service;
    private List<FeRsvTicketPrioRule> rules;

    @BeforeEach
    void setUp() {
        rules = new ArrayList<>();
        service = new PriorityJudgeService(new StubRepository());
    }

    @Test
    @DisplayName("无规则命中时兜底 P3")
    void noRuleFallsBackToP3() {
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("fault", "空调不制冷")));
    }

    @Test
    @DisplayName("无规则时返回空列表也兜底 P3")
    void emptyRuleListFallsBackToP3() {
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of()));
    }

    @Test
    @DisplayName("formData 为 null 不抛异常")
    void nullFormDataSafe() {
        assertEquals(PriorityEnum.P3, service.judge(1L, null));
    }

    @Test
    @DisplayName("单规则命中取其目标优先级")
    void singleRuleMatched() {
        rules.add(rule(1, "停机", "isDown", "eq", "true", "P1"));
        assertEquals(PriorityEnum.P1, service.judge(1L, Map.of("isDown", "true")));
    }

    @Test
    @DisplayName("多规则命中取最严重而非最宽松")
    void multipleRulesTakeMostSevere() {
        rules.add(rule(1, "生产区", "area", "eq", "生产", "P2"));
        rules.add(rule(2, "已停机", "isDown", "eq", "true", "P1"));
        rules.add(rule(3, "影响人数", "affectCount", "gt", "100", "P3"));
        // 同时命中 P2/P1/P3，结果必须是 P1。
        // 若实现取最宽松会得 P3，一次真实停机会被按低优先级时限处理
        Map<String, Object> data = new HashMap<>();
        data.put("area", "生产");
        data.put("isDown", "true");
        data.put("affectCount", 500);
        assertEquals(PriorityEnum.P1, service.judge(1L, data));
    }

    @Test
    @DisplayName("gt 与 ge 边界：等于阈值时只有 ge 命中")
    void gtAndGeBoundary() {
        rules.add(rule(1, "大于100", "cnt", "gt", "100", "P1"));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("cnt", 100)));
        rules.clear();
        rules.add(rule(2, "大于等于100", "cnt", "ge", "100", "P1"));
        assertEquals(PriorityEnum.P1, service.judge(1L, Map.of("cnt", 100)));
    }

    @Test
    @DisplayName("eq 数值与字符串视为相等")
    void eqTreatsNumberAndStringAlike() {
        rules.add(rule(1, "三级", "level", "eq", "3", "P2"));
        assertEquals(PriorityEnum.P2, service.judge(1L, Map.of("level", 3)));
        assertEquals(PriorityEnum.P2, service.judge(1L, Map.of("level", "3")));
    }

    @Test
    @DisplayName("in 支持逗号分隔多值")
    void inMatchesMultiValue() {
        rules.add(rule(1, "关键区域", "areaCode", "in", "A01,A02,A03", "P1"));
        assertEquals(PriorityEnum.P1, service.judge(1L, Map.of("areaCode", "A02")));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("areaCode", "B01")));
    }

    @Test
    @DisplayName("in 支持数字与文本混合候选")
    void inSupportsMixedCandidates() {
        rules.add(rule(1, "混合", "code", "in", "1,紧急", "P1"));
        assertEquals(PriorityEnum.P1, service.judge(1L, Map.of("code", 1)));
        assertEquals(PriorityEnum.P1, service.judge(1L, Map.of("code", "紧急")));
    }

    @Test
    @DisplayName("contains 对多值集合任一项命中即算命中")
    void containsOnCollection() {
        rules.add(rule(1, "含机房", "tags", "contains", "机房", "P1"));
        assertEquals(PriorityEnum.P1, service.judge(1L, Map.of("tags", List.of("空调", "机房"))));
        assertEquals(PriorityEnum.P1, service.judge(1L, Map.of("tags", new String[]{"机房"})));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("tags", List.of("空调"))));
    }

    @Test
    @DisplayName("布尔值参与数值比较：停机 true 按 1 判 ge 1")
    void booleanParticipatesInNumericCompare() {
        rules.add(rule(1, "已停机", "isDown", "ge", "1", "P1"));
        // 不转布尔的话规则永不命中，现象是「配了没效果」，极难自查
        assertEquals(PriorityEnum.P1, service.judge(1L, Map.of("isDown", true)));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("isDown", false)));
    }

    @Test
    @DisplayName("BigDecimal 字段可直接参与数值比较")
    void bigDecimalFieldComparable() {
        rules.add(rule(1, "金额大", "amount", "gt", "1000", "P2"));
        assertEquals(PriorityEnum.P2, service.judge(1L, Map.of("amount", new BigDecimal("2000.50"))));
    }

    @Test
    @DisplayName("字段缺失判不命中，不按空值比较")
    void missingFieldNotMatched() {
        // 「影响人数 <= 0 → P4」这类兜底规则若把缺失当 0，会把没填的事静默降级
        rules.add(rule(1, "影响为零", "affectCount", "eq", "0", "P4"));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("other", "x")));
    }

    @Test
    @DisplayName("字段存在但值为 null 同样不命中")
    void nullFieldValueNotMatched() {
        Map<String, Object> data = new HashMap<>();
        data.put("affectCount", null);
        rules.add(rule(1, "影响为零", "affectCount", "eq", "0", "P4"));
        assertEquals(PriorityEnum.P3, service.judge(1L, data));
    }

    @Test
    @DisplayName("值转不动数字时判不命中而不是抛异常")
    void nonNumericValueNotMatched() {
        // 若抛 NumberFormatException，用户侧表现为「报修提交失败」，
        // 实际只是某条规则配错，不该拦住报修
        rules.add(rule(1, "数量大", "affectCount", "gt", "100", "P1"));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("affectCount", "很多")));
    }

    @Test
    @DisplayName("未知比较符按不命中处理，不猜语义")
    void unknownOperatorNotMatched() {
        rules.add(rule(1, "乱配的规则", "cnt", "between", "1,2", "P1"));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("cnt", 1)));
    }

    @Test
    @DisplayName("fieldCode 为空的坏配置被跳过，不影响其他规则")
    void blankFieldCodeSkipped() {
        rules.add(rule(1, "坏配置", null, "eq", "1", "P1"));
        rules.add(rule(2, "正常规则", "cnt", "gt", "10", "P2"));
        assertEquals(PriorityEnum.P2, service.judge(1L, Map.of("cnt", 20)));
    }

    @Test
    @DisplayName("目标优先级配错时兜底 P3 而非崩溃")
    void unknownTargetPrioFallsBack() {
        rules.add(rule(1, "配错优先级", "cnt", "gt", "10", "P99"));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("cnt", 20)));
    }

    @Test
    @DisplayName("in 的期望值为空时不命中")
    void inWithBlankExpectationNotMatched() {
        rules.add(rule(1, "空候选", "code", "in", " , , ", "P1"));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("code", "A01")));
    }

    @Test
    @DisplayName("contains 期望值为空时不命中")
    void containsWithBlankExpectationNotMatched() {
        rules.add(rule(1, "空子串", "name", "contains", "  ", "P1"));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("name", "空调")));
    }

    @Test
    @DisplayName("eq 期望值为空时不命中")
    void eqWithNullExpectationNotMatched() {
        rules.add(rule(1, "空期望", "name", "eq", null, "P1"));
        assertEquals(PriorityEnum.P3, service.judge(1L, Map.of("name", "")));
    }

    private FeRsvTicketPrioRule rule(long id, String name, String field, String op, String value, String target) {
        FeRsvTicketPrioRule rule = new FeRsvTicketPrioRule();
        rule.setId(id);
        rule.setName(name);
        rule.setFieldCode(field);
        rule.setOperator(op);
        rule.setValue(value);
        rule.setTargetPrio(target);
        rule.setEnabled("1");
        rule.setDelFlag("0");
        return rule;
    }

    /** 规则替身：直接返回预置列表，判定逻辑不关心规则的持久化过程 */
    private class StubRepository implements FeRsvTicketPrioRuleRepository {

        @Override
        public List<FeRsvTicketPrioRule> listEnabledForJudge(Long serviceId) {
            return new ArrayList<>(rules);
        }

        @Override
        public List<FeRsvTicketPrioRule> listByServiceId(Long serviceId) {
            return new ArrayList<>(rules);
        }

        @Override
        public FeRsvTicketPrioRule selectById(Long id) {
            return rules.stream().filter(r -> r.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public Long insert(FeRsvTicketPrioRule rule) {
            rules.add(rule);
            return rule.getId();
        }

        @Override
        public int update(FeRsvTicketPrioRule rule) {
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return rules.removeIf(r -> r.getId().equals(id)) ? 1 : 0;
        }

        /** 本类用例只测优先级判定，分页检索不在覆盖面内，返回空页即可 */
        @Override
        public PageResult<FeRsvTicketPrioRule> selectPage(
                int pageNum, int pageSize,
                Long serviceId, String keyword) {
            return PageResult.empty(pageNum, pageSize);
        }
    }
}
