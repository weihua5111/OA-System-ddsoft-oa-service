package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 社区小组描述表
 * <p>
 * 存储小组的详细描述信息
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
@TableName("community_group_description")
public class CommunityGroupDescriptionPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 小组描述内容（富文本）
     */
    private String description;

    /**
     * 处理后的描述内容（纯文本，用于搜索）
     */
    private String descriptionHandler;
}
