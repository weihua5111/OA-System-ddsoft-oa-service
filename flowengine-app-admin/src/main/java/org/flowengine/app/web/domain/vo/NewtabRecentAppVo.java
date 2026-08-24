package org.flowengine.app.web.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 最近使用应用VO
 * 20260515-陈伟华-最近使用应用返回对象
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Data
public class NewtabRecentAppVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 应用ID
     */
    private Long appId;

    /**
     * 应用名称
     */
    private String appName;

    /**
     * 应用URL
     */
    private String appUrl;

    /**
     * 应用图标
     */
    private String appIcon;

    /**
     * 使用次数
     */
    private Integer useCount;

    /**
     * 最后使用时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastUseTime;

    /**
     * 来源:pc/mobile
     */
    private String source;
}
