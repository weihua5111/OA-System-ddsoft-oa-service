package org.flowengine.admin.application.market.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 应用市场-精品/推荐应用VO
 *
 * @author 陈伟华
 */
@Data
public class MarketAppSimpleVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String appName;

    private String appGroup;

    private String appGroupName;

    private String webIcon;

    private BigDecimal price;

    private String installed;

    private LocalDateTime createTime;
}
