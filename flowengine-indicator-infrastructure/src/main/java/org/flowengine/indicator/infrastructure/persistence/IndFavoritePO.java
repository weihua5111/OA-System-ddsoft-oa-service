package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 指标收藏持久化对象（ind_favorite）。按用户隔离；无 del_flag，取消收藏物理删。
 * 唯一索引 (user_id, indicator_id) 兜底并发重复收藏。
 */
@Data
@Accessors(chain = true)
@TableName("ind_favorite")
public class IndFavoritePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private String indicatorId;

    private String tenantId;

    private LocalDateTime createTime;
}