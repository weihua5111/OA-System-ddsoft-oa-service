package org.flowengine.workflow.infrastructure.portal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 搜索历史记录持久化对象
 * 对应表：fe_search_history
 */
@Data
@TableName("fe_search_history")
public class SearchHistoryPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 搜索关键词
     */
    private String keyword;

    /**
     * 搜索类型：workflow=工作流，document=文档，all=全部
     */
    private String searchType;

    /**
     * 搜索来源模块
     */
    private String sourceModule;

    /**
     * 搜索结果数量
     */
    private Integer resultCount;

    /**
     * 点击次数
     */
    private Integer clickCount;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
