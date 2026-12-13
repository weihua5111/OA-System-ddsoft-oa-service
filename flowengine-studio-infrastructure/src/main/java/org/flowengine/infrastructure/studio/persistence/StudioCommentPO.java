package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_comment 持久化对象（M4 studio B2 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_comment")
public class StudioCommentPO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属项目ID */
    private Long projectId;

    /** 所属页面ID */
    private Long pageId;

    /** 绑定的节点 ID（可为空，表示纯坐标定位） */
    private String nodeId;

    /** 画布 X 坐标 */
    private BigDecimal posX;

    /** 画布 Y 坐标 */
    private BigDecimal posY;

    /** 评论内容 */
    private String content;

    /** 父评论 ID（回复时填写，顶层评论为空） */
    private Long parentId;

    /** 是否已解决：0未解决 1已解决 */
    private String resolved;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;
}
