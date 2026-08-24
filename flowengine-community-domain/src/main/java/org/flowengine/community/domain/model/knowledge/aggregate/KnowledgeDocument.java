package org.flowengine.community.domain.model.knowledge.aggregate;

import lombok.*;
import java.time.LocalDateTime;

/**
 * 知识文档聚合根
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KnowledgeDocument {
    
    /**
     * 文档ID
     */
    private String id;
    
    /**
     * 分类ID
     */
    private String categoryId;
    
    /**
     * 标题
     */
    private String title;
    
    /**
     * 内容
     */
    private String content;
    
    /**
     * 作者ID
     */
    private Long authorId;
    
    /**
     * 作者名称
     */
    private String authorName;
    
    /**
     * 标签，逗号分隔
     */
    private String tags;
    
    /**
     * 状态：0-草稿，1-已发布，2-已归档
     */
    private Integer status;
    
    /**
     * 阅读数量
     */
    private Integer viewCount;
    
    /**
     * 点赞数量
     */
    private Integer likeCount;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    
    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
    
    /**
     * 创建人
     */
    private Long createBy;
    
    /**
     * 更新人
     */
    private Long updateBy;
}
