package org.flowengine.wiki.domain.model.wiki.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 词条收藏实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WikiFavorite extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public WikiFavorite() {
    }

    public WikiFavorite(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 词条ID */
    private Long articleId;

    /** 词条标题 */
    private String articleTitle;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 创建时间 */
    private LocalDateTime createTime;
}
