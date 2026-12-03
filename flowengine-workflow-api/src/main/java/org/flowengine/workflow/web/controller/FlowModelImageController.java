package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.FlowModelImageService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程图控制器 - 对应 flowsvc 的 FlowModelImageController
 * 提供流程图和流程实例图的生成接口
 *
 * <p>20260719：恢复 void 输出二进制 PNG。前端改用原生 XMLHttpRequest + arraybuffer
 * 直接拿二进制，避开所有 axios 拦截器链问题。</p>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/model/image")
@Tag(name = "流程图管理", description = "流程图生成相关接口")
@SaCheckLogin
public class FlowModelImageController {

    private final FlowModelImageService flowModelImageService;

    /**
     * 获取流程模型图
     * 对应 flowsvc 的 GET /flow/model/image/modelImage
     */
    @GetMapping(value = "/modelImage", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "获取流程模型图", description = "根据流程模型ID获取流程图")
    public void modelImage(
            @Parameter(description = "流程模型ID") @RequestParam String id,
            HttpServletResponse response) {
        log.info("获取流程模型图: id={}", id);
        try {
            byte[] imageBytes = flowModelImageService.generateModelImage(id);
            log.info("【modelImage】service 返回 bytes.length={}", imageBytes == null ? -1 : imageBytes.length);

            if (imageBytes != null && imageBytes.length > 0) {
                response.setContentType(MediaType.IMAGE_PNG_VALUE);
                response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
                response.getOutputStream().write(imageBytes);
                response.getOutputStream().flush();
                log.info("【modelImage】成功写出 PNG, {} bytes", imageBytes.length);
            } else {
                log.warn("【modelImage】service 返回空，写 404 文本");
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                response.setContentType("text/plain;charset=UTF-8");
                response.getWriter().write("流程图不存在");
                response.getWriter().flush();
            }
        } catch (IOException e) {
            log.error("获取流程模型图失败: {}", e.getMessage(), e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        } catch (Exception e) {
            log.error("【modelImage】controller 未预期异常: {}", e.getMessage(), e);
            throw e;
        }
    }

    /**
     * 获取流程实例图(带高亮)
     * 对应 flowsvc 的 GET /flow/model/image/instImage
     */
    @GetMapping(value = "/instImage", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "获取流程实例图", description = "根据流程实例ID获取带高亮的流程图")
    public void instImage(
            @Parameter(description = "用户访问令牌") @RequestParam(required = false) String userAccessToken,
            @Parameter(description = "流程实例ID") @RequestParam String id,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            HttpServletResponse response) {
        log.info("获取流程实例图: instId={}, stepId={}", id, stepId);

        try {
            byte[] imageBytes = flowModelImageService.generateInstImage(id, stepId);

            if (imageBytes != null && imageBytes.length > 0) {
                response.setContentType(MediaType.IMAGE_PNG_VALUE);
                response.getOutputStream().write(imageBytes);
                response.getOutputStream().flush();
            } else {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                response.getWriter().write("流程实例图不存在");
            }
        } catch (IOException e) {
            log.error("获取流程实例图失败: {}", e.getMessage(), e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}
