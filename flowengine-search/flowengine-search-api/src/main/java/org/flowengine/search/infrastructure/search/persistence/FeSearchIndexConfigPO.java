package org.flowengine.search.infrastructure.search.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 搜索索引配置持久化实体
 * 对应表: fe_search_index_config
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_search_index_config")
public class FeSearchIndexConfigPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String indexName;
    private String indexLabel;
    private String tableName;
    private String pkField;
    private String titleField;
    private String contentFields;
    private String searchFields;
    private String sortField;
    private Integer searchWeight;
    private String enabled;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String delFlag;
}