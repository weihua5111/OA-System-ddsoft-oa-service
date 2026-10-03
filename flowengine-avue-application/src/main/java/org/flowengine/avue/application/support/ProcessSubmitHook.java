package org.flowengine.avue.application.support;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;

/**
 * 20261003-chenweihua：行为 C「发起流程」提交钩子
 * <p>
 * 业务行写库后，调现成端点 POST /workflow/process/instance/start 发起 BPMN 流程，
 * businessKey 用 inst_id（计划 D4 定板口径）；发起成功即交棒——后续审批
 * 全部在待办中心进行，本渲染页只读状态列（B8 联查）。
 * <p>
 * 走内部 HTTP 而非直接注入 workflow 服务：avue 模块不引入 flowengine-workflow
 * 依赖（D3 红线，保证模块独立编译）。本进程所有端点都被 SaInterceptor 登录
 * 链拦截，故透传当前请求的登录凭证（Authorization + clientid + X-User-Id）。
 * <p>
 * 失败（HTTP 异常 / 上游返回非 200）抛业务异常 → 业务行整体回滚，不留孤儿数据。
 */
@Slf4j
@Component
public class ProcessSubmitHook implements AvueSubmitHook {

    /** 内部调用本进程 workflow 端点；缺省 http://localhost:8083，可经 avue.workflow.base-url 覆盖 */
    @Value("${avue.workflow.base-url:http://localhost:8083}")
    private String workflowBaseUrl;

    @Autowired(required = false)
    private RestClient.Builder restClientBuilder;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /** 连接 / 读取超时：内部调用不允许长期挂起占用线程池 */
    private static final int CONNECT_TIMEOUT_MS = 3_000;
    private static final int READ_TIMEOUT_MS = 10_000;

    @Override
    public boolean supports(String addBehavior) {
        return "process".equals(addBehavior);
    }

    @Override
    public void afterSubmit(AvueSubmitContext context) {
        if (restClientBuilder == null) {
            throw new ServiceException("流程发起失败：发起服务未就绪");
        }
        String token = StpUtil.getTokenValue();
        if (token == null || token.isBlank()) {
            throw new ServiceException("流程发起失败：无法取得登录凭证");
        }
        String starter = LoginHelper.getUserIdStr();
        if (starter == null || starter.isBlank()) {
            throw new ServiceException("流程发起失败：无法识别发起人");
        }

        Map<String, Object> body = new HashMap<>(5);
        body.put("procKey", context.getProcKey());
        body.put("title", context.getTitle());
        body.put("businessKey", context.getInstId());
        body.put("businessType", "avue");
        body.put("formData", context.getData());

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        requestFactory.setReadTimeout(READ_TIMEOUT_MS);

        String respBody;
        try {
            // clone() 避免污染注入的共享 builder（baseUrl/超时是 builder 级状态）
            respBody = restClientBuilder.clone()
                    .baseUrl(workflowBaseUrl)
                    .requestFactory(requestFactory)
                    .build()
                    .post()
                    .uri("/workflow/process/instance/start")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header(LoginHelper.CLIENT_KEY, currentClientId())
                    .header("X-User-Id", starter)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (Exception e) {
            log.warn("[ProcessSubmit] 流程发起调用失败: {}", e.getMessage());
            throw new ServiceException("流程发起失败：" + e.getMessage());
        }
        checkWorkflowResponse(respBody);
    }

    /** 当前请求的 clientid（与 token 绑定，安全链校验用）；JWT 模式下校验可跳过，取不到就忽略 */
    private String currentClientId() {
        try {
            return SaHolder.getRequest().getHeader(LoginHelper.CLIENT_KEY);
        } catch (Exception e) {
            return null;
        }
    }

    /** 上游返回 code=200 视为发起成功；其余一律抛异常触发整体回滚 */
    private void checkWorkflowResponse(String respBody) {
        if (respBody == null || respBody.isBlank()) {
            throw new ServiceException("流程发起失败：上游无响应");
        }
        try {
            Map<String, Object> resp = OBJECT_MAPPER.readValue(respBody, new TypeReference<Map<String, Object>>() {
            });
            Object code = resp.get("code");
            if (code == null || !isSuccessCode(code)) {
                Object msg = resp.get("msg");
                throw new ServiceException("流程发起失败：" + (msg == null ? respBody : msg));
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[ProcessSubmit] 上游响应解析失败: {}", respBody);
            throw new ServiceException("流程发起失败：上游响应异常");
        }
    }

    /** 20261003-chenweihua P3-1：上游 R.code 为 int(200)，防御式兼容 Integer/Long/字符串形态 */
    private static boolean isSuccessCode(Object code) {
        if (code instanceof Number n) {
            return n.intValue() == 200;
        }
        return "200".equals(String.valueOf(code));
    }
}