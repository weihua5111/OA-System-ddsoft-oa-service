package org.flowengine.studio.api;

import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：草稿预览一次性 token 只读页面。
 * <p>
 * 仅供本机 Playwright 渲染器访问：{@code GET /studio/ai/vision/preview/{token}}；
 * token 一次性且短 TTL（默认 60s），取用即焚；无 token/已用/过期返回 404。
 * 返回纯静态 HTML（无脚本、无外链、禁缓存），不暴露任何其他接口数据。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/ai/vision/preview")
public class StudioAiVisionPreviewController {

    private final DraftPreviewService draftPreviewService;

    @SaIgnore
    @GetMapping(value = "/{token}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> preview(@PathVariable("token") String token) {
        // 20261228-chenweihua STUDIO-AI-21 OI-1：先查可重复预览 token（页面并排对比/刷新可重复读取），
        // 未命中再按既有一次性 token 消费（渲染器语义不变，取用即焚）。
        DraftPreviewService.PageResponse page = draftPreviewService.serveReusable(token);
        if (!page.found()) {
            page = draftPreviewService.serve(token);
        }
        if (!page.found() || page.html() == null) {
            return ResponseEntity.status(404)
                    .contentType(MediaType.TEXT_HTML)
                    .cacheControl(CacheControl.noStore())
                    .body("<!DOCTYPE html><html><body>预览链接不存在或已失效</body></html>");
        }
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_HTML, java.nio.charset.StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy",
                        "default-src 'none'; style-src 'unsafe-inline'; img-src data:; font-src 'none'; script-src 'none'")
                .body(page.html());
    }
}
