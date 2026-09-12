package org.flowengine.application.im.service;

import com.alibaba.fastjson2.JSONObject;
import org.springframework.web.multipart.MultipartFile;

import java.util.Optional;

/**
 * P1-2 语音消息服务：上传校验、URL 查询、转写（可选）。
 */
public interface ImVoiceMessageService {

    /**
     * 上传语音文件，返回 {url,name,size}（相对路径 url，如 /im/yyyy-MM/xxx.webm）。
     * <p>浏览器录音默认 webm/opus；亦接受 mp3/wav/amr/ogg/m4a。</p>
     */
    JSONObject uploadVoice(MultipartFile file);

    /** 按消息 ID 取语音可访问 URL（相对路径）。 */
    Optional<String> getVoiceUrl(String msgId);

    /**
     * 语音转文字（可选能力）。未接入 ASR 时返回 empty。
     */
    Optional<String> transcribe(String msgId, MultipartFile file);
}
