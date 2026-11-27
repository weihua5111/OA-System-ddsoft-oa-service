package org.flowengine.wiki.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261127-chenweihua
 * 百科文档持久化对象（fe_wiki_article）。
 * tags 为 JSON 数组字符串；content 为已清洗 HTML，content_text 为去标签纯文本。
 */
@Data
@Accessors(chain = true)
@TableName("fe_wiki_article")
public class WikiArticlePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long spaceId;

    private Long categoryId;

    private String title;

    private String summary;

    private String content;

    private String contentText;

    private String tags;

    /** draft/published/archived */
    private String status;

    private String topFlag;

    private String essenceFlag;

    private Integer version;

    private Integer readCount;

    private Integer likeCount;

    private Integer favoriteCount;

    private Long authorId;

    private LocalDateTime publishTime;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
