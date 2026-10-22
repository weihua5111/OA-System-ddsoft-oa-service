package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.im.domain.BaseEntity;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImTopLeftCorner PO
 * <p>
 * Infrastructure layer persistence object for corner UI customization
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("im_top_left_corner")
public class ImTopLeftCornerPO extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 左上角配置 ID（{@code left_corner_id} 的旧别名，等价于 {@link #id}）
     * <p>
     * 20261022-修复：表 {@code im_top_left_corner} 无此列（旧别名只存在于
     * {@code im_settings_corner} 表）。不加 {@code exist = false} 时 MyBatis-Plus 会把它
     * 当成真实列拼进 SELECT，导致 {@code 错误: 字段 "left_corner_id" 不存在}。
     * 与 {@link ImCustomListPO} 的同类旧字段处理方式一致。
     */
    @TableField(exist = false)
    private Long leftCornerId;

    /** Owner user ID */
    private Long userId;

    /** Corner name */
    private String cornerName;

    /** Icon URL */
    private String photo;

    /** Corner position: TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT */
    private String cornerPosition;

    /**
     * 前端应用面板分区: top / rightTop / rightCenter / rightBottom
     * <p>
     * 20261017-chenweihua-新增。与 {@code cornerPosition} 是两套独立语义:
     * 前者是角标在屏幕上的几何位置, 后者是 IM 右侧面板里归到哪一区,
     * 由配置方直接填前端原值(数据驱动), 不做互相推断。
     * 口径见 {@link org.flowengine.im.domain.model.value.FrontZone}。
     */
    private String frontZone;

    /** Left Corner Position (alias for cornerPosition) */
    @TableField(exist = false)
    private String leftCornerPosition;

    /** Overall Arrangement（表无此列，仅领域扩展） */
    @TableField(exist = false)
    private String overallArrangement;

    /** Corner type: LINK, MINIPROGRAM, H5, NATIVE */
    private String cornerType;

    /** Click jump URL */
    private String cornerUrl;

    /** Left Corner URL (alias for cornerUrl) */
    @TableField(exist = false)
    private String leftCornerUrl;

    /** URL type: LINK, MINIPROGRAM, H5, NATIVE */
    private String urlType;

    /** Miniprogram original ID / H5 page path / etc */
    private String urlContent;

    /** Authority Management（表无此列，仅领域扩展） */
    @TableField(exist = false)
    private String authorityManagement;

    /** Authority Management Content（表无此列，仅领域扩展） */
    @TableField(exist = false)
    private String authorityManagementContent;

    /** Num（表无此列，仅领域扩展） */
    @TableField(exist = false)
    private String num;

    /** Display order */
    private Integer cornerOrder;

    /** Is enabled */
    private Boolean isEnabled;

    /** Show condition (JSON format) */
    private String showCondition;

    /** Start display time */
    private LocalDateTime startTime;

    /** End display time */
    private LocalDateTime endTime;

    /** Click count */
    private Integer clickCount;

    /** Show count */
    private Integer showCount;
}
