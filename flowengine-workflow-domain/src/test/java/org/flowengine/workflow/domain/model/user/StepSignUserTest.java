package org.flowengine.workflow.domain.model.user;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 步骤会签人员领域模型行为锁定测试。
 *
 * <p>AD-002 第一批（TaskSignService 注入端口化）：模型自 StepSignUserPO 平移，
 * 锁住两处与 PO 逐字一致的语义——stepSignUserId 的 UUID 兜底（null/空串触发、
 * 显式值原样保留）与 instid/stepid 兼容访问器（与 instId/stepId 同一字段两种读法）。
 */
@Tag("dev")
class StepSignUserTest {

    @Test
    void stepSignUserId为null或空串时兜底生成32位UUID() {
        for (String bad : new String[]{null, ""}) {
            StepSignUser row = new StepSignUser();
            row.setStepSignUserId(bad);
            String generated = row.getStepSignUserId();
            assertTrue(generated != null && generated.length() == 32,
                    "兜底应生成去横线 UUID，实际: " + generated);
            assertTrue(generated.matches("[0-9a-f]{32}"));
        }
    }

    @Test
    void 两次兜底生成不同的UUID() {
        StepSignUser a = new StepSignUser();
        StepSignUser b = new StepSignUser();
        a.setStepSignUserId(null);
        b.setStepSignUserId(null);
        assertNotEquals(a.getStepSignUserId(), b.getStepSignUserId());
    }

    @Test
    void 显式传入的stepSignUserId原样保留() {
        StepSignUser row = new StepSignUser();
        row.setStepSignUserId("fixed-id-001");
        assertEquals("fixed-id-001", row.getStepSignUserId());
    }

    @Test
    void instid与stepid兼容访问器读写同一字段且getStepId显式可读() {
        StepSignUser row = new StepSignUser();
        row.setInstid("inst-1");
        row.setStepid("step-1");
        assertEquals("inst-1", row.getInstid());
        assertEquals("step-1", row.getStepid());
        assertEquals("step-1", row.getStepId());

        row.setInstid("inst-2");
        row.setStepid("step-2");
        assertEquals("inst-2", row.getInstid());
        assertEquals("step-2", row.getStepid());
        assertEquals("step-2", row.getStepId());
    }
}