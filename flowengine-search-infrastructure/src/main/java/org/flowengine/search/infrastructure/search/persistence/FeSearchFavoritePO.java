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

    // 20261022-chenweihua：实表主键是 bigint（序列 fe_search_favorite_seq），不是 UUID 字符串；
    // 改用雪花 ID 与本仓「主键雪花 ID」约定一致，也避免 UUID 串写进 bigint 列直接报错。
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String userId;
    @com.baomidou.mybatisplus.annotation.TableField("name")
    private String title;
    @com.baomidou.mybatisplus.annotation.TableField("remark")
    private String summary;
    @com.baomidou.mybatisplus.annotation.TableField("search_type")
    private String sourceModule;
    @com.baomidou.mybatisplus.annotation.TableField("keyword")
    private String sourceId;
    @com.baomidou.mybatisplus.annotation.TableField("filter_params")
    private String accessUrl;
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String tags;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String delFlag;
}