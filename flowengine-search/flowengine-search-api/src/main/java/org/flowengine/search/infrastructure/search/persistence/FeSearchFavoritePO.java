package org.flowengine.search.infrastructure.search.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 搜索收藏持久化实体
 * 对应表: fe_search_favorite
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_search_favorite")
public class FeSearchFavoritePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String userId;
    private String title;
    private String summary;
    private String sourceModule;
    private String sourceId;
    private String accessUrl;
    private String tags;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String delFlag;
}