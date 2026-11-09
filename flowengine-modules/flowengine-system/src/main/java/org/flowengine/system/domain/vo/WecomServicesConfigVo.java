package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 企业微信服务页配置出参。
 *
 * <p>无配置记录时返回全空字符串与空数组，让展示端用同一个判据识别「未配置」，
 * 不需要额外区分 404/null/空对象三种形态。</p>
 */
@Data
public class WecomServicesConfigVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String carouselId;

    private String infoColumnId;

    private String helpColumnId;

    private String serviceImage;

    private String serviceHtml;

    private List<String> appIds;

    private LocalDateTime updateTime;
}
