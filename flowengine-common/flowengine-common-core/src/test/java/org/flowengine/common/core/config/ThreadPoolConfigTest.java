package org.flowengine.common.core.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.concurrent.FutureTask;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 定时任务线程池异常打印回归：被取消的任务（future.get 抛 CancellationException）不是异常，
 * 不应再把 ERROR + "null" 堆栈刷进日志；真正的执行异常仍须保留 ERROR 记录。
 */
@Tag("dev")
@Tag("local")
class ThreadPoolConfigTest {

    private ListAppender<ILoggingEvent> attachAppender(Logger logger) {
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    @Test
    void cancelledFutureShouldNotLogError() {
        Logger logger = (Logger) LoggerFactory.getLogger(ThreadPoolConfig.class);
        ListAppender<ILoggingEvent> appender = attachAppender(logger);
        try {
            FutureTask<String> task = new FutureTask<>(() -> "ok");
            task.cancel(true);

            ThreadPoolConfig.printException(task, null);

            assertThat(appender.list).noneMatch(event -> event.getLevel() == Level.ERROR);
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void failedFutureShouldStillLogError() {
        Logger logger = (Logger) LoggerFactory.getLogger(ThreadPoolConfig.class);
        ListAppender<ILoggingEvent> appender = attachAppender(logger);
        try {
            FutureTask<String> task = new FutureTask<>(() -> {
                throw new IllegalStateException("boom");
            });
            task.run();

            ThreadPoolConfig.printException(task, null);

            assertThat(appender.list)
                .anyMatch(event -> event.getLevel() == Level.ERROR && "boom".equals(event.getMessage()));
        } finally {
            logger.detachAppender(appender);
        }
    }
}