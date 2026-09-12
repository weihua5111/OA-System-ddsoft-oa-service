package org.flowengine.application.im.service;

import com.alibaba.fastjson2.JSONObject;
import org.springframework.web.multipart.MultipartFile;

import java.util.Optional;

/**
 * P1-3 视频消息：上传校验、按消息取 URL。
 */
public interface ImVideoMessageService {

    /**
     * 上传视频，返回 {url,name,size}（相对路径，如 /im/yyyy-MM/xxx.mp4）。
     */
    JSONObject uploadVideo(MultipartFile file);

    /** 按消息 ID 取视频 URL（相对路径）。 */
    Optional<String> getVideoUrl(String msgId);
}
