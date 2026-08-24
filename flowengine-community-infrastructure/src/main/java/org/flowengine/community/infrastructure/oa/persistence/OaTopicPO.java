package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA专题PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("oa_topic")
@KeySequence("oa_topic_seq")
public class OaTopicPO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 专题标题 */
    @TableField("title")
    private String title;

    /** 专题摘要 */
    @TableField("summary")
    private String summary;

    /** 专题内容 */
    @TableField("content")
    private String content;

    /** 专题类型: application/work/service */
    @TableField("type")
    private String type;

    /** 封面图片URL */
    @TableField("cover_image")
    private String coverImage;

    /** 专题状态: draft/published/archived */
    @TableField("status")
    private String status;

    /** 浏览量 */
    @TableField("view_count")
    private Integer viewCount;

    /** 发布时间 */
    @TableField("publish_time")
    private LocalDateTime publishTime;

    /** 排序 */
    @TableField("sort")
    private Integer sort;
}
