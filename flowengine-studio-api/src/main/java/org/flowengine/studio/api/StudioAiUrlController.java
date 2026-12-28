package org.flowengine.studio.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.url.StudioAiUrlApplicationService;
import org.flowengine.studio.application.ai.url.UrlConstants;
import org.flowengine.studio.application.ai.url.UrlException;
import org.flowengine.studio.application.ai.url.UrlPolicyService;
import org.flowengine.studio.application.ai.url.UrlRunCommand;
import org.flowengine.studio.application.ai.url.UrlRunResult;
import org.springframework.http.MediaType;

import java.util.LinkedHashMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-22：URL 抓取与网页复刻 REST 接口（配置/抓取-复刻 run/查询/取消）。
 * <p>
 * 端点：
 * <ul>
 *   <li>{@code GET /studio/ai/url/config}：租户级开关、允许协议/端口/上限/视口/模式与告知文案；</li>
 *   <li>{@code POST /studio/ai/url/clone}：受控抓取 URL 并复刻为同款低代码页面（只读 GET；不代填凭据、不提交表单）；</li>
 *   <li>{@code GET /studio/ai/url/runs/{runId}}：URL 复刻 run 记录摘要（只读；租户隔离）；</li>
 *   <li>{@code POST /studio/ai/url/runs/{runId}/cancel}：取消运行中的 URL 复刻任务。</li>
 * </ul>
 * 控制器只做参数转发与身份/租户提取；安全校验、编排与错误码映射分别在应用服务与
 * {@link StudioAiUrlExceptionHandler} 中完成。不直接改页面/版本；传入 pageId 时仅新增标准草稿
 * （应用/回滚走 Action Mesh HITL）。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/ai/url")
@SaCheckLogin
public class StudioAiUrlController {

    private final UrlPolicyService policyService;
    private final StudioAiUrlApplicationService urlApplicationService;

    @GetMapping("/config")
    public R<Map<String, Object>> config() {
        return R.ok(policyService.config(currentTenant()));
    }

    @PostMapping(value = "/clone", consumes = MediaType.APPLICATION_JSON_VALUE)
    public R<Map<String, Object>> cloneUrl(@RequestBody CloneRequest body) {
        if (body == null) {
            throw new UrlException(UrlConstants.ERR_BAD_REQUEST, "请求体不能为空");
        }
        UrlRunCommand command = new UrlRunCommand(
                currentTenant(),
                currentUserId(),
                isAdminQuietly(),
                parseOptionalLong(body.getProjectId(), "projectId"),
                parseOptionalLong(body.getPageId(), "pageId"),
                body.getUrl(),
                body.getInstruction(),
                body.getGenerateDraftPreview() == null || body.getGenerateDraftPreview(),
                body.getMultiViewport() == null || body.getMultiViewport(),
                null,
                body.getSessionId(),
                body.getWorkaiRunId());
        UrlRunResult result = urlApplicationService.run(command);
        return R.ok(toCloneResponse(result));
    }

    /**
     * 20261228-chenweihua STUDIO-AI-22 OI-1：clone 响应在 run 摘要之外带回 SIR 文档（区块级审阅）、
     * UI Document、落库草稿 id 与并排预览可重复 token；previewToken 仅出现在响应体，不写入 run 摘要。
     */
    private static Map<String, Object> toCloneResponse(UrlRunResult result) {
        Map<String, Object> out = new LinkedHashMap<>(result.toMap());
        if (result.sir() != null) {
            out.put("sir", result.sir());
        }
        if (result.compiledDocument() != null) {
            out.put("document", result.compiledDocument());
        }
        if (result.draftId() != null && !result.draftId().isBlank()) {
            out.put("draftId", result.draftId());
        }
        if (result.previewToken() != null && !result.previewToken().isBlank()) {
            out.put("previewToken", result.previewToken());
        }
        if (result.draftError() != null && !result.draftError().isBlank()) {
            out.put("draftError", result.draftError());
        }
        return out;
    }

    @GetMapping("/runs/{runId}")
    public R<Map<String, Object>> run(@PathVariable("runId") String runId) {
        return R.ok(urlApplicationService.getRun(currentTenant(), runId));
    }

    @PostMapping("/runs/{runId}/cancel")
    public R<Map<String, Object>> cancel(@PathVariable("runId") String runId) {
        return R.ok(urlApplicationService.cancel(currentTenant(), runId));
    }

    private static Long parseOptionalLong(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (Exception e) {
            throw new UrlException(UrlConstants.ERR_BAD_REQUEST, field + " 格式不正确");
        }
    }

    private static Long currentUserId() {
        try {
            return Long.valueOf(LoginHelper.getUserIdStr());
        } catch (Exception e) {
            throw new UrlException(UrlConstants.ERR_BAD_REQUEST, "当前用户身份无效");
        }
    }

    private static String currentTenant() {
        String tenantId = TenantHelper.getTenantId();
        return tenantId == null || tenantId.isBlank() ? "000000" : tenantId;
    }

    private static boolean isAdminQuietly() {
        try {
            return LoginHelper.isAdmin();
        } catch (Exception e) {
            return false;
        }
    }

    public static class CloneRequest {
        private String url;
        private String instruction;
        private String projectId;
        private String pageId;
        private Boolean generateDraftPreview;
        private Boolean multiViewport;
        private String sessionId;
        private String workaiRunId;

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getInstruction() {
            return instruction;
        }

        public void setInstruction(String instruction) {
            this.instruction = instruction;
        }

        public String getProjectId() {
            return projectId;
        }

        public void setProjectId(String projectId) {
            this.projectId = projectId;
        }

        public String getPageId() {
            return pageId;
        }

        public void setPageId(String pageId) {
            this.pageId = pageId;
        }

        public Boolean getGenerateDraftPreview() {
            return generateDraftPreview;
        }

        public void setGenerateDraftPreview(Boolean generateDraftPreview) {
            this.generateDraftPreview = generateDraftPreview;
        }

        public Boolean getMultiViewport() {
            return multiViewport;
        }

        public void setMultiViewport(Boolean multiViewport) {
            this.multiViewport = multiViewport;
        }

        public String getSessionId() {
            return sessionId;
        }

        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }

        public String getWorkaiRunId() {
            return workaiRunId;
        }

        public void setWorkaiRunId(String workaiRunId) {
            this.workaiRunId = workaiRunId;
        }
    }
}
