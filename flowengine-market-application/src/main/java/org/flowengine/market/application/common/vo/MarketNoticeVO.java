package org.flowengine.market.application.common.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.market.domain.model.value.NoticeLevel;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ??VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MarketNoticeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String title;
    private String content;
    private String type;
    private String level;
    private NoticeLevel noticeLevel;
    private String status;
    private LocalDateTime publishTime;
    private LocalDateTime createTime;
}
