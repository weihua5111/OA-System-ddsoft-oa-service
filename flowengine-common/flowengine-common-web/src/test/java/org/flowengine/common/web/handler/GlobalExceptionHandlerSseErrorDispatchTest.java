package org.flowengine.common.web.handler;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 回归：SSE 长连接被客户端断开后，Tomcat ERROR 分发重入错误页写错误体时，错误属性 Map 无法按
 * 已提交的 text/event-stream 序列化；GlobalExceptionHandler 应把它当正常断连静默处理，不记 ERROR。
 */
@Tag("local")
class GlobalExceptionHandlerSseErrorDispatchTest {

    private Logger logger;
    private ListAppender<ILoggingEvent> appender;
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @BeforeEach
    void attachAppender() {
        logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
    }

    @Test
    void sseErrorDispatch_doesNotLogError() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/fe/im/transport/sse/connect");
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/fe/im/transport/sse/connect");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);

        handler.handleHttpMessageNotWritable(
                new HttpMessageNotWritableException(
                        "No converter for [class java.util.LinkedHashMap] with preset Content-Type 'text/event-stream'"),
                request, response);

        long errorCount = appender.list.stream().filter(ev -> ev.getLevel() == Level.ERROR).count();
        assertEquals(0, errorCount, "SSE 断连后的错误分发不应记 ERROR");
    }

    @Test
    void normalSerializationFailure_stillLogsError() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/audit/v1/std/biz-domain/tree");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        handler.handleHttpMessageNotWritable(
                new HttpMessageNotWritableException("No converter for [class java.util.LinkedHashMap]"),
                request, response);

        long errorCount = appender.list.stream().filter(ev -> ev.getLevel() == Level.ERROR).count();
        assertEquals(1, errorCount, "非 SSE 错误分发的序列化失败仍应记 ERROR");
    }
}