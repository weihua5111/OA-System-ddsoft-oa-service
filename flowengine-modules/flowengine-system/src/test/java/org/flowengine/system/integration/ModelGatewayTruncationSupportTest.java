package org.flowengine.system.integration;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationRequest;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261227-chenweihua（STUDIO-AI-07）：finish_reason=length 截断检测与分片重试单测。
 */
@Tag("local")
class ModelGatewayTruncationSupportTest {

    private static InvocationRequest baseRequest() {
        return new InvocationRequest(1L, "primary", "aliyun", 200, 100, "http://x", "OPENAI_COMPATIBLE",
                "k", "deepseek", "chat", "生成一个大 JSON", 512, 0.2);
    }

    @Test
    void truncatedFirstSliceTriggersContinuationAndAggregatesUsage() {
        List<InvocationRequest> seen = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        ModelGatewayInvocationPort port = req -> {
            seen.add(req);
            int n = calls.incrementAndGet();
            if (n == 1) {
                return new InvocationResult("{\"a\":1,", null, 10, 4, true, "length");
            }
            return new InvocationResult("\"b\":2}", null, 12, 5, true, "stop");
        };

        InvocationResult result = ModelGatewayTruncationSupport.invokeWithContinuation(port, baseRequest(), 2, null);

        assertEquals("{\"a\":1,\"b\":2}", result.content());
        assertEquals("stop", result.finishReason());
        assertEquals(22, result.promptTokens());
        assertEquals(9, result.completionTokens());
        assertTrue(result.usageMeasured());
        assertEquals(2, calls.get());
        assertTrue(seen.get(0).messages().isEmpty(), "首片沿用旧单 prompt 形态（无 messages）");
        assertEquals(3, seen.get(1).messages().size());
        assertEquals("assistant", seen.get(1).messages().get(1).role());
        assertEquals("{\"a\":1,", seen.get(1).messages().get(1).content());
        assertEquals("user", seen.get(1).messages().get(2).role());
        assertTrue(seen.get(1).messages().get(2).content().contains("继续输出剩余内容"));
    }

    @Test
    void stillTruncatedAfterMaxContinuationsFailsExplicitly() {
        AtomicInteger calls = new AtomicInteger();
        ModelGatewayInvocationPort port = req -> {
            calls.incrementAndGet();
            return new InvocationResult("part", null, 1, 1, true, "length");
        };

        ServiceException ex = assertThrows(ServiceException.class,
                () -> ModelGatewayTruncationSupport.invokeWithContinuation(port, baseRequest(), 2, null));
        assertTrue(ex.getMessage().contains("MODEL_OUTPUT_TRUNCATED"));
        assertEquals(3, calls.get(), "首片 + 最多 2 次续写");
    }

    @Test
    void recognizesLengthAndMaxTokensFinishReasons() {
        assertTrue(ModelGatewayTruncationSupport.isTruncated("length"));
        assertTrue(ModelGatewayTruncationSupport.isTruncated("MAX_TOKENS"));
        assertEquals(false, ModelGatewayTruncationSupport.isTruncated("stop"));
        assertEquals(false, ModelGatewayTruncationSupport.isTruncated(null));
    }
}
