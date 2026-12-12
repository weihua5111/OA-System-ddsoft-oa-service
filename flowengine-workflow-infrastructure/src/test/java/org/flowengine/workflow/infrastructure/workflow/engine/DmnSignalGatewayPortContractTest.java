package org.flowengine.workflow.infrastructure.workflow.engine;

import org.flowengine.workflow.domain.gateway.DmnEngineGateway;
import org.flowengine.workflow.domain.gateway.SignalEventGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DmnEngineGateway / SignalEventGateway 端口契约（wfapi1，cm1 幂等端口化同口径）。
 *
 * <p>锁住：实现类只加 implements、实现体零改动（端口可赋值性 = Spring 按接口注入
 * 仍是同一 Bean）；端口方法集取控制器实际调用的最小子集（两参 sendSignal 重载刻意不进端口）；
 * 端口签名零 Flowable 框架类型。
 */
@DisplayName("DMN/信号端口可赋值性与最小子集")
@Tag("dev")
class DmnSignalGatewayPortContractTest {

    @Test
    @DisplayName("DmnEngineService 可赋值给 DmnEngineGateway，端口恰为控制器消费的 8 方法")
    void dmn端口可赋值与最小子集() {
        assertThat(DmnEngineGateway.class).isAssignableFrom(DmnEngineService.class);
        Set<String> methods = Arrays.stream(DmnEngineGateway.class.getDeclaredMethods())
                .map(Method::getName).collect(Collectors.toSet());
        assertThat(methods).containsExactlyInAnyOrder(
                "getEngineInfo", "deployDmn", "listDecisions", "getDecisionByKey",
                "executeDecisionWithSingleResult", "executeDecision", "listDeployments", "deleteDeployment");
    }

    @Test
    @DisplayName("SignalEventService 可赋值给 SignalEventGateway，端口恰为控制器消费的 5 方法")
    void signal端口可赋值与最小子集() {
        assertThat(SignalEventGateway.class).isAssignableFrom(SignalEventService.class);
        Set<String> methods = Arrays.stream(SignalEventGateway.class.getDeclaredMethods())
                .map(Method::getName).collect(Collectors.toSet());
        assertThat(methods).containsExactlyInAnyOrder(
                "sendSignal", "sendSignalGlobal", "listSignalSubscriptions",
                "listSignalSubscriptionsByProcessInstance", "countSignalSubscriptions");
        // 两参 sendSignal 重载控制器未调用，刻意不进端口
        assertThat(Arrays.stream(SignalEventGateway.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("sendSignal"))
                .findFirst().orElseThrow().getParameterCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("两端口签名零 Flowable 框架类型（domain 不吞引擎 API）")
    void 端口签名零框架类型() {
        for (Class<?> port : new Class<?>[]{DmnEngineGateway.class, SignalEventGateway.class}) {
            for (Method m : port.getDeclaredMethods()) {
                assertThat(m.getReturnType().getName()).doesNotStartWith("org.flowable");
                for (Class<?> p : m.getParameterTypes()) {
                    assertThat(p.getName()).doesNotStartWith("org.flowable");
                }
            }
        }
    }
}