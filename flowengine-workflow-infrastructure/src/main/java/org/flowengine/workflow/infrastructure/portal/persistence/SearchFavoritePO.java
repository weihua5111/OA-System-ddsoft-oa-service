package org.flowengine.workflow.infrastructure.portal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 搜索收藏持久化对象
 * 对应表：fe_search_favorite
 */
@Data
@TableName("fe_search_favorite")
public class SearchFavoritePO implements Serializable {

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
     * 收藏关键词
     */
    private String keyword;

    /**
     * 收藏名称（用户自定义名称）
     */
    private String name;

    /**
     * 搜索类型：workflow=工作流，document=文档，all=全部
     */
    private String searchType;

    /**
     * 附加筛选条件（JSON格式）
     */
    private String filterParams;

    /**
     * 备注说明
     */
    private String remark;

    /**
     * 排序值
     */
    private Integer sortOrder;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
