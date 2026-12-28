package org.flowengine.studio.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-12 WP2：Studio 受管数据源代理接口。
 * <p>
 * 预览/发布取数统走后端：{@code POST /studio/data-source/proxy} 仅转发经 Action 网关执行
 * {@code studio.data.source.resolve}（契约/Policy/幂等/审计由网关统一承担；业务规则在应用层
 * {@code StudioDataSourceProxyApplicationService}）。Controller 不直连领域服务、不做业务判断。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/data-source")
@SaCheckLogin
public class StudioDataSourceProxyController {

    static final String ACTION_RESOLVE = "studio.data.source.resolve";

    private final StudioWriteActionPort studioWriteActionPort;

    @PostMapping("/proxy")
    public R<Map<String, Object>> proxy(@RequestBody ProxyRequest body) {
        if (body == null) {
            throw new IllegalArgumentException("请求体不能为空");
        }
        Map<String, Object> args = new LinkedHashMap<>();
        String pageId = trimToNull(body.getPageId());
        if (pageId == null) {
            throw new IllegalArgumentException("pageId 不能为空");
        }
        String dataSourceId = trimToNull(body.getDataSourceId());
        if (dataSourceId == null) {
            throw new IllegalArgumentException("dataSourceId 不能为空");
        }
        args.put("pageId", pageId);
        args.put("dataSourceId", dataSourceId);
        String callArgs = trimToNull(body.getArgs());
        if (callArgs != null) {
            args.put("args", callArgs);
        }
        String confirmCode = firstNonBlank(body.getConfirmCode(), StudioRestActionSupport.confirmCode());
        if (confirmCode != null) {
            args.put("confirmCode", confirmCode);
        }
        String requestKey = firstNonBlank(body.getRequestKey(), StudioRestActionSupport.requestKey());
        if (requestKey != null) {
            args.put("requestKey", requestKey);
        }
        Map<String, Object> outcome = studioWriteActionPort.invoke(ACTION_RESOLVE, args, requestKey, confirmCode);
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok(StudioRestActionSupport.result(outcome));
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a.trim();
        }
        if (b != null && !b.isBlank()) {
            return b.trim();
        }
        return null;
    }

    /** 数据源代理请求体：args 为 JSON 字符串（对象），confirmCode/requestKey 可走请求体或请求头。 */
    public static class ProxyRequest {
        private String pageId;
        private String dataSourceId;
        private String args;
        private String confirmCode;
        private String requestKey;

        public String getPageId() {
            return pageId;
        }

        public void setPageId(String pageId) {
            this.pageId = pageId;
        }

        public String getDataSourceId() {
            return dataSourceId;
        }

        public void setDataSourceId(String dataSourceId) {
            this.dataSourceId = dataSourceId;
        }

        public String getArgs() {
            return args;
        }

        public void setArgs(String args) {
            this.args = args;
        }

        public String getConfirmCode() {
            return confirmCode;
        }

        public void setConfirmCode(String confirmCode) {
            this.confirmCode = confirmCode;
        }

        public String getRequestKey() {
            return requestKey;
        }

        public void setRequestKey(String requestKey) {
            this.requestKey = requestKey;
        }
    }
}
