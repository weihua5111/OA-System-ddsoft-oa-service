package org.flowengine.common.web.handler;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.flowengine.common.core.domain.R;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 回归：缺少必需查询参数（如 /okr/stat/summary 不带 cycleId）应返回 code=400 的客户端参数错误，
 * 并记 WARN 而不是落入未知异常兜底记 ERROR + 全堆栈。
 */
@Tag("local")
class GlobalExceptionHandlerMissingParamTest {

    @RestController
    static class StatStubController {

        @GetMapping("/okr/stat/summary")
        public R<Object> summary(@RequestParam Long cycleId) {
            return R.ok(cycleId);
        }
    }

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new StatStubController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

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
    void missingRequiredParam_returns400CodeWithoutErrorLog() throws Exception {
        mockMvc.perform(get("/okr/stat/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("缺少必需的请求参数[cycleId]"));

        long errorCount = appender.list.stream().filter(ev -> ev.getLevel() == Level.ERROR).count();
        assertEquals(0, errorCount, "缺少请求参数不应记 ERROR");
        long warnCount = appender.list.stream().filter(ev -> ev.getLevel() == Level.WARN).count();
        assertEquals(1, warnCount, "缺少请求参数应记一条 WARN");
    }

    @Test
    void withParam_returnsOk() throws Exception {
        mockMvc.perform(get("/okr/stat/summary").param("cycleId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(1));
    }
}