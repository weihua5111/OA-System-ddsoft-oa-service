package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImVideoMessageService;
import org.flowengine.common.core.domain.R;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * P1-3 视频消息 API。
 * <p>推荐：本接口 upload → {@code POST /fe/im/message/send}（contentType=VIDEO，content=URL，duration∈ext）。</p>
 */
@Slf4j
@Tag(name = "IM视频消息")
@RestController
@RequestMapping("/fe/im/video")
@RequiredArgsConstructor
public class ImVideoController {

    private final ImVideoMessageService videoMessageService;

    @SaCheckLogin
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传视频文件", description = "支持 mp4/webm/mov/avi 等，最大 100MB，返回 {url,name,size}")
    public R<JSONObject> upload(@RequestPart("file") MultipartFile file) {
        try {
            return R.ok(videoMessageService.uploadVideo(file));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Video] 上传失败: {}", e.getMessage(), e);
            return R.fail("视频上传失败");
        }
    }

    @SaCheckLogin
    @GetMapping("/url/{msgId}")
    @Operation(summary = "获取视频文件URL")
    public R<JSONObject> getUrl(@PathVariable String msgId) {
        try {
            return videoMessageService.getVideoUrl(msgId)
                    .map(url -> {
                        JSONObject body = new JSONObject();
                        body.put("msgId", msgId);
                        body.put("url", url);
                        return R.ok(body);
                    })
                    .orElseGet(() -> R.fail("视频消息不存在或无文件"));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }
}
