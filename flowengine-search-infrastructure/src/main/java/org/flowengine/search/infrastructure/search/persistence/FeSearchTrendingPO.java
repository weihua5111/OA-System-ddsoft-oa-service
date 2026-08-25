package org.flowengine.search.infrastructure.search.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 热门搜索持久化实体
 * 对应表: fe_search_trending
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_search_trending")
public class FeSearchTrendingPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String keyword;
    private Long searchCount;
    private LocalDateTime lastSearchTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String delFlag;
}