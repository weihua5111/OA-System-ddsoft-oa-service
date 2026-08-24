package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 社区小组标签关联表
 * <p>
 * 存储文章与小组标签的关联关系
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
@TableName("community_group_label_rel")
public class CommunityGroupLabelRelPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 标签ID
     */
    private Long labelId;

    /**
     * 文章ID
     */
    private Long articleId;
}
