package org.flowengine.workai.domain.error;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * 锁住 WaErrorCode 收敛后的对外输出与改造前逐字一致。
 *
 * <p>改造内容：新增 getCode()/getMessage()，并把 WaChatException 三个工厂方法的
 * 硬编码文案改为引用枚举。判据不是「看起来对」，而是码值与文案与改造前完全相同——
 * WorkAiController.sendError 下发的 code 取 code.name()，message 取异常自带文案，
 * 两者都必须不变，否则前端分支会走错。
 *
 * <p>期望字符串取自改造前的源码字面量（WaChatException 工厂方法与 Controller 兜底），
 * 不是从新实现反推，避免「把断言改成当前实际值」的迁就。
 */
@Tag("local")
class WaErrorCodeContractTest {

    @Test
    void getCode_shouldEqualEnumName_asSentByController() {
        for (WaErrorCode c : WaErrorCode.values()) {
            assertEquals(c.name(), c.getCode(), "code 必须等于 name()，与 SSE payload 的既有取值一致");
        }
    }

    @Test
    void getMessage_shouldMatchPreChangeLiterals() {
        assertEquals("尚未配置可用的模型，请联系管理员配置模型地址、密钥与模型名称",
                WaErrorCode.AI_PROVIDER_UNCONFIGURED.getMessage());
        assertEquals("AI 服务繁忙，请稍后重试", WaErrorCode.AI_BUSY.getMessage());
        assertEquals("已停止生成", WaErrorCode.AI_ABORTED.getMessage());
        assertEquals("对话失败，请稍后重试", WaErrorCode.AI_INTERNAL_ERROR.getMessage());
    }

    @Test
    void factories_shouldCarrySameCodeAndMessageAsBefore() {
        WaChatException unconfigured = WaChatException.providerUnconfigured();
        assertSame(WaErrorCode.AI_PROVIDER_UNCONFIGURED, unconfigured.code());
        assertEquals("尚未配置可用的模型，请联系管理员配置模型地址、密钥与模型名称", unconfigured.getMessage());

        WaChatException busy = WaChatException.busy();
        assertSame(WaErrorCode.AI_BUSY, busy.code());
        assertEquals("AI 服务繁忙，请稍后重试", busy.getMessage());

        WaChatException aborted = WaChatException.aborted();
        assertSame(WaErrorCode.AI_ABORTED, aborted.code());
        assertEquals("已停止生成", aborted.getMessage());
    }

    @Test
    void invalidRequest_shouldKeepCallerSuppliedMessage() {
        // 该码的文案由调用方按具体原因传入，枚举不得覆盖它
        WaChatException e = WaChatException.invalidRequest("模型 xxx 不支持");
        assertSame(WaErrorCode.AI_INVALID_REQUEST, e.code());
        assertEquals("模型 xxx 不支持", e.getMessage());
    }
}
