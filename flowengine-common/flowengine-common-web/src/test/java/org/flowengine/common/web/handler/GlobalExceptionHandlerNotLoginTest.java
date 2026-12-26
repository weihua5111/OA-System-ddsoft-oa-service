package org.flowengine.common.web.handler;

import cn.dev33.satoken.exception.NotLoginException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 回归：SSE 接口（produces=text/event-stream）未登录时，GlobalExceptionHandler 仍须返回 401 + JSON。
 * <p>客户端 Accept 只有 text/event-stream 时，JSON 消息转换器不能因内容协商失败把 401 退化成空响应 500。
 */
@Tag("local")
class GlobalExceptionHandlerNotLoginTest {

    @RestController
    static class SseStubController {

        @PostMapping(value = "/studio/ai/generate", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
        public Object generate() {
            throw new NotLoginException(NotLoginException.NOT_TOKEN_MESSAGE, "login", NotLoginException.NOT_TOKEN);
        }
    }

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SseStubController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void sseAcceptOnly_returns401Json() throws Exception {
        mockMvc.perform(post("/studio/ai/generate")
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void acceptAny_returns401Json() throws Exception {
        mockMvc.perform(post("/studio/ai/generate")
                        .accept(MediaType.ALL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(401));
    }
}