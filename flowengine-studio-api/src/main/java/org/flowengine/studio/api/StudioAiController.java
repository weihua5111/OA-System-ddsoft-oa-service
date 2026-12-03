package org.flowengine.studio.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.StudioAiApplicationService;
import org.flowengine.studio.application.ai.StudioAiStreamEvent;
import org.flowengine.studio.application.dto.StudioAiGenerateRequest;
import org.flowengine.studio.application.dto.StudioAiProviderUpsertRequest;
import org.flowengine.studio.application.dto.StudioAiProviderView;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiProviderConfig;
import org.flowengine.studio.domain.ai.AiProviderException;
import org.flowengine.studio.domain.ai.AiProviderSummary;
import org.flowengine.studio.domain.ai.AiProviderType;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio AI REST / SSE 接口。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/ai")
@SaCheckLogin
public class StudioAiController {

    /**
     * 模型调用最长 5 分钟，略大于应用层 provider 的 60 秒默认连接超时。
     * 超时由 emitter 回调取消任务，避免浏览器断开后上游请求继续占用线程。
     */
    private static final long DEFAULT_STREAM_TIMEOUT_MS = 320_000L;

    private final StudioAiApplicationService studioAiApplicationService;
    private final StudioAiConcurrencyGuard concurrencyGuard;

    @Value("${flowengine.studio.ai.request-timeout-ms:320000}")
    private long streamTimeoutMs = DEFAULT_STREAM_TIMEOUT_MS;

    @GetMapping("/models")
    public R<List<AiProviderSummary>> models() {
        return R.ok(studioAiApplicationService.listAvailable(currentTenant()));
    }

    @PostMapping(value = "/generate", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter generate(@RequestBody StudioAiGenerateRequest body) {
        AiGenerationRequest request = toGenerationRequest(body);
        String tenantId = currentTenant();
        String userId = LoginHelper.getUserIdStr();
        String providerId = body.getProviderId();
        SseEmitter emitter = new SseEmitter(streamTimeoutMs);
        StudioAiConcurrencyGuard.Admission admission = concurrencyGuard.tryAcquire(tenantId, userId);
        if (admission == null) {
            completeBusy(emitter);
            return emitter;
        }

        AtomicBoolean taskFinished = new AtomicBoolean();
        Future<?>[] taskRef = new Future<?>[1];
        Runnable cancelTask = () -> {
            Future<?> task = taskRef[0];
            if (task != null && !taskFinished.get()) {
                task.cancel(true);
            }
            admission.close();
        };
        emitter.onCompletion(cancelTask);
        emitter.onTimeout(() -> {
            cancelTask.run();
            emitter.complete();
        });
        emitter.onError(error -> cancelTask.run());

        try {
            taskRef[0] = concurrencyGuard.submit(() -> {
                try {
                    studioAiApplicationService.generateStreaming(
                            tenantId,
                            userId,
                            providerId,
                            request,
                            event -> send(emitter, event)
                    );
                    taskFinished.set(true);
                    emitter.complete();
                } catch (Exception error) {
                    taskFinished.set(true);
                    log.warn("[StudioAI] 生成失败: {}", error.getMessage());
                    try {
                        send(emitter, StudioAiStreamEvent.error(safeMessage(error)));
                    } catch (Exception ignored) {
                        // emitter 可能已断开；onCompletion 仍会负责释放额度
                    }
                    emitter.completeWithError(error);
                } finally {
                    admission.close();
                }
            });
        } catch (RejectedExecutionException error) {
            admission.close();
            log.warn("[StudioAI] 全局并发队列已满，拒绝请求");
            completeBusy(emitter);
        }
        return emitter;
    }

    private void completeBusy(SseEmitter emitter) {
        try {
            send(emitter, StudioAiStreamEvent.error("AI 服务繁忙，请稍后重试"));
        } catch (Exception error) {
            log.warn("[StudioAI] 忙碌提示发送失败: {}", error.getMessage());
        }
        emitter.complete();
    }

    @GetMapping("/providers")
    public R<List<StudioAiProviderView>> providers() {
        List<StudioAiProviderView> views = studioAiApplicationService.listManageable(currentTenant()).stream()
                .map(this::toView)
                .toList();
        return R.ok(views);
    }

    @PostMapping("/providers")
    public R<StudioAiProviderView> createProvider(@RequestBody StudioAiProviderUpsertRequest body) {
        AiProviderConfig saved = studioAiApplicationService.saveConfig(
                currentTenant(),
                toConfigForCreate(body),
                true,
                LoginHelper.getUserIdStr()
        );
        return R.ok(toView(saved));
    }

    @PutMapping("/providers/{id}")
    public R<StudioAiProviderView> updateProvider(@PathVariable String id, @RequestBody StudioAiProviderUpsertRequest body) {
        body.setId(id);
        boolean replaceKey = body.getApiKey() != null && !body.getApiKey().isBlank();
        AiProviderConfig existing = studioAiApplicationService.listManageable(currentTenant()).stream()
                .filter(c -> c.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("AI 配置不存在"));
        AiProviderConfig merged = new AiProviderConfig(
                id,
                body.getName() == null ? existing.name() : body.getName(),
                body.getProviderType() == null ? existing.type() : AiProviderType.valueOf(body.getProviderType().trim().toUpperCase(Locale.ROOT)),
                body.getBaseUrl() == null ? existing.baseUrl() : body.getBaseUrl(),
                body.getModel() == null ? existing.model() : body.getModel(),
                replaceKey ? body.getApiKey() : existing.apiKey(),
                body.getEnabled() == null ? existing.enabled() : body.getEnabled(),
                body.getTimeoutSeconds() == null ? existing.timeoutSeconds() : body.getTimeoutSeconds(),
                body.getMaxOutputTokens() == null ? existing.maxOutputTokens() : body.getMaxOutputTokens(),
                body.getMaxConcurrent() == null ? existing.maxConcurrent() : body.getMaxConcurrent()
        );
        AiProviderConfig saved = studioAiApplicationService.saveConfig(
                currentTenant(), merged, replaceKey, LoginHelper.getUserIdStr());
        return R.ok(toView(saved));
    }

    @DeleteMapping("/providers/{id}")
    public R<Void> deleteProvider(@PathVariable String id) {
        studioAiApplicationService.deleteConfig(currentTenant(), id);
        return R.ok();
    }

    @PutMapping("/providers/{id}/enabled")
    public R<StudioAiProviderView> enableProvider(@PathVariable String id, @RequestParam boolean enabled) {
        AiProviderConfig saved = studioAiApplicationService.setEnabled(
                currentTenant(), id, enabled, LoginHelper.getUserIdStr());
        return R.ok(toView(saved));
    }

    @PostMapping("/providers/{id}/test")
    public R<String> testProvider(@PathVariable String id) {
        return R.ok(studioAiApplicationService.testConnection(currentTenant(), id));
    }

    private void send(SseEmitter emitter, StudioAiStreamEvent event) {
        try {
            emitter.send(SseEmitter.event().name(event.type()).data(event));
        } catch (Exception e) {
            throw new AiProviderException("SSE 推送失败: " + e.getMessage(), e);
        }
    }

    private AiGenerationRequest toGenerationRequest(StudioAiGenerateRequest body) {
        if (body == null || body.getTaskType() == null || body.getPrompt() == null) {
            throw new IllegalArgumentException("taskType 与 prompt 不能为空");
        }
        AiTaskType taskType = AiTaskType.valueOf(body.getTaskType().trim().toUpperCase(Locale.ROOT));
        AiUiGenerationMode uiMode = null;
        if (body.getUiMode() != null && !body.getUiMode().isBlank()) {
            uiMode = AiUiGenerationMode.valueOf(body.getUiMode().trim().toUpperCase(Locale.ROOT));
        }
        int maxTokens = body.getMaxOutputTokens() == null ? 4096 : body.getMaxOutputTokens();
        return new AiGenerationRequest(taskType, uiMode, body.getPrompt(), body.getPageContext(), body.getSelectionContext(), maxTokens);
    }

    private AiProviderConfig toConfigForCreate(StudioAiProviderUpsertRequest body) {
        if (body == null || body.getName() == null || body.getProviderType() == null || body.getModel() == null) {
            throw new IllegalArgumentException("name/providerType/model 不能为空");
        }
        return new AiProviderConfig(
                "new",
                body.getName(),
                AiProviderType.valueOf(body.getProviderType().trim().toUpperCase(Locale.ROOT)),
                body.getBaseUrl(),
                body.getModel(),
                body.getApiKey() == null ? "" : body.getApiKey(),
                body.getEnabled() == null || body.getEnabled(),
                body.getTimeoutSeconds() == null ? 60 : body.getTimeoutSeconds(),
                body.getMaxOutputTokens() == null ? 4096 : body.getMaxOutputTokens(),
                body.getMaxConcurrent() == null ? 2 : body.getMaxConcurrent()
        );
    }

    private StudioAiProviderView toView(AiProviderConfig config) {
        StudioAiProviderView view = new StudioAiProviderView();
        view.setId(config.id());
        view.setName(config.name());
        view.setType(config.type());
        view.setBaseUrl(config.baseUrl());
        view.setModel(config.model());
        view.setEnabled(config.enabled());
        view.setTimeoutSeconds(config.timeoutSeconds());
        view.setMaxOutputTokens(config.maxOutputTokens());
        view.setMaxConcurrent(config.maxConcurrent());
        view.setApiKeyConfigured(config.apiKey() != null && !config.apiKey().isBlank());
        view.setEnvDefault(config.id().startsWith("env:"));
        return view;
    }

    private static String currentTenant() {
        String tenantId = TenantHelper.getTenantId();
        return tenantId == null || tenantId.isBlank() ? "000000" : tenantId;
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            return "AI 生成失败";
        }
        return message.length() > 240 ? message.substring(0, 240) : message;
    }
}
