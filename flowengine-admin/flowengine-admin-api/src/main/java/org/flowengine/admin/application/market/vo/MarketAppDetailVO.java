package org.flowengine.admin.application.market.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 应用市场-应用详情VO
 *
 * @author 陈伟华
 */
@Data
public class MarketAppDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String appName;

    private String appGroup;

    private String appGroupName;

    private String appNoun;

    private String webIcon;

    private BigDecimal price;

    private String trialVersion;

    private String twoLevelApp;

    private String recommend;

    private String boutique;

    private String selected;

    private String description;

    private String detailDescription;

    private List<String> screenshotList;

    private String version;

    private String minVersion;

    private String developer;

    private String contact;

    private String website;

    private Integer installCount;

    private Integer sort;

    private String status;

    private String installed;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
