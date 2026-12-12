package org.flowengine.workflow.config.facade;

import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * SysCcFacadeAdapter 行为锁定（wfapi1 归位 infrastructure 前先写先绿）。
 *
 * <p>锁点：空白入参守卫、null/空结果口径、null/空白 ccToUserId 过滤 + distinct、
 * 异常兜底返回空集合绝不抛错。归位后包名一字不改，本测试随类迁往 infra 复验。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SysCcFacadeAdapter 抄送人解析")
@Tag("dev")
class SysCcFacadeAdapterLockTest {

    @Mock
    private InstCCMapper instCCMapper;

    @InjectMocks
    private SysCcFacadeAdapter adapter;

    private static InstCCPO cc(String userId) {
        InstCCPO po = new InstCCPO();
        po.setCcToUserId(userId);
        return po;
    }

    @Test
    @DisplayName("空白 instId/stepId 直接返回空集合，不查库")
    void 空白入参守卫() {
        assertThat(adapter.getCcUserIds(null, "s")).isEmpty();
        assertThat(adapter.getCcUserIds(" ", "s")).isEmpty();
        assertThat(adapter.getCcUserIds("i", null)).isEmpty();
        assertThat(adapter.getCcUserIds("i", " ")).isEmpty();
        verifyNoInteractions(instCCMapper);
    }

    @Test
    @DisplayName("查询结果为 null 或空时返回空集合")
    void null与空结果口径() {
        when(instCCMapper.selectByInstIdAndStepId("i", "s")).thenReturn(null);
        assertThat(adapter.getCcUserIds("i", "s")).isEmpty();
        when(instCCMapper.selectByInstIdAndStepId("i", "s")).thenReturn(List.of());
        assertThat(adapter.getCcUserIds("i", "s")).isEmpty();
    }

    @Test
    @DisplayName("null/空白 ccToUserId 被过滤且结果 distinct 保序")
    void 过滤与去重() {
        when(instCCMapper.selectByInstIdAndStepId("i", "s"))
                .thenReturn(Arrays.asList(cc("u1"), cc(null), cc(" "), cc("u2"), cc("u1")));
        assertThat(adapter.getCcUserIds("i", "s")).containsExactly("u1", "u2");
    }

    @Test
    @DisplayName("查询抛异常时兜底返回空集合")
    void 异常兜底() {
        when(instCCMapper.selectByInstIdAndStepId("i", "s")).thenThrow(new RuntimeException("db down"));
        assertThat(adapter.getCcUserIds("i", "s")).isEmpty();
    }
}