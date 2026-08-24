package org.flowengine.community.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专题视图对象（Domain层使用）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TopicVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String title;
    private String summary;
    private String content;
    private String type;
    private String coverImage;
    private String status;
    private Integer viewCount;
    private LocalDateTime publishTime;
    private Integer sort;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
