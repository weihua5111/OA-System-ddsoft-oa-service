package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImVoiceMessageService;
import org.flowengine.common.core.domain.R;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * P1-2 语音消息 API。
 * <p>推荐发送链路仍是：统一上传或本接口 upload → {@code POST /fe/im/message/send}（contentType=VOICE）。</p>
 */
@Slf4j
@Tag(name = "IM语音消息")
@RestController
@RequestMapping("/fe/im/voice")
@RequiredArgsConstructor
public class ImVoiceController {

    private final ImVoiceMessageService voiceMessageService;

    @SaCheckLogin
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传语音文件", description = "支持 webm/mp3/wav/amr/ogg/m4a，返回 {url,name,size}")
    public R<JSONObject> upload(@RequestPart("file") MultipartFile file) {
        try {
            return R.ok(voiceMessageService.uploadVoice(file));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Voice] 上传失败: {}", e.getMessage(), e);
            return R.fail("语音上传失败");
        }
    }

    @SaCheckLogin
    @GetMapping("/url/{msgId}")
    @Operation(summary = "获取语音文件URL")
    public R<JSONObject> getUrl(@PathVariable String msgId) {
        try {
            return voiceMessageService.getVoiceUrl(msgId)
                    .map(url -> {
                        JSONObject body = new JSONObject();
                        body.put("msgId", msgId);
                        body.put("url", url);
                        return R.ok(body);
                    })
                    .orElseGet(() -> R.fail("语音消息不存在或无文件"));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SaCheckLogin
    @PostMapping(value = "/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "语音转文字（可选）", description = "未接入 ASR 时返回未开通")
    public R<JSONObject> transcribe(
            @RequestParam(required = false) String msgId,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        return voiceMessageService.transcribe(msgId, file)
                .map(text -> {
                    JSONObject body = new JSONObject();
                    body.put("text", text);
                    body.put("msgId", msgId);
                    return R.ok(body);
                })
                .orElseGet(() -> R.fail("语音转文字未开通"));
    }
}
