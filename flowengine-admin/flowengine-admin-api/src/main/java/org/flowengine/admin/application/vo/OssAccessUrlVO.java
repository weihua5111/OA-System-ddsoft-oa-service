package org.flowengine.admin.application.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文件访问 URL 响应 VO
 *
 * @author 陈伟华
 */
@Data
public class OssAccessUrlVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 相对/绝对 URL */
    private String url;

    /** 过期时间（永久 URL 为 null） */
    private LocalDateTime expiredTime;

    /** 类型：permanent / temporary */
    private String accessType;
}