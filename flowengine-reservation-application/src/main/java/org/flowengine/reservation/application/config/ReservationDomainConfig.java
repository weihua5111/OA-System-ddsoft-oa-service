package org.flowengine.reservation.application.config;

import org.flowengine.reservation.domain.service.BookingRuleValidator;
import org.flowengine.reservation.domain.service.DispatchEngine;
import org.flowengine.reservation.domain.service.OrderNoGenerator;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 运行域领域服务的 Bean 装配。
 * 20261007-chenweihua：这几个类刻意不加 {@code @Component}——
 * 它们是无状态纯计算的领域服务，属于领域层，领域层不应依赖 Spring 注解
 * （编码规范 §0.1 的「与技术栈少耦合」正是指这类地方：将来换框架时这几个类一行不用改）。
 *
 * <p>装配放在应用层是因为「怎么把领域对象接进容器」是应用层的知识，
 * 不是领域层的知识。
 *
 * <p>OrderStateMachine 由 P0 提供且已有单测覆盖，此处只做注册，不重复实现。
 */
@Configuration
public class ReservationDomainConfig {

    @Bean
    public OrderStateMachine orderStateMachine() {
        return new OrderStateMachine();
    }

    @Bean
    public OrderNoGenerator orderNoGenerator() {
        return new OrderNoGenerator();
    }

    @Bean
    public BookingRuleValidator bookingRuleValidator() {
        return new BookingRuleValidator();
    }

    @Bean
    public DispatchEngine dispatchEngine() {
        return new DispatchEngine();
    }
}
