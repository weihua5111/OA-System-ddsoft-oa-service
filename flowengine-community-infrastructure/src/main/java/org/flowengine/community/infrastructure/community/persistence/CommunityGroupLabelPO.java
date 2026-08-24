package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 社区小组标签表
 * <p>
 * 存储小组的标签信息
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
@TableName("community_group_label")
public class CommunityGroupLabelPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 标签名称
     */
    private String labelName;

    /**
     * 标签颜色
     */
    private String labelColor;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 关联文章数
     */
    private Integer articleCount;
}
