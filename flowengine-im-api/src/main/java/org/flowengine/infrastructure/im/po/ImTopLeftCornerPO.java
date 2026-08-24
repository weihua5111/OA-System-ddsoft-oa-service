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

    /** Left Corner ID (alias for id) */
    private Long leftCornerId;

    /** Owner user ID */
    private Long userId;

    /** Corner name */
    private String cornerName;

    /** Icon URL */
    private String photo;

    /** Corner position: TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT */
    private String cornerPosition;

    /** Left Corner Position (alias for cornerPosition) */
    private String leftCornerPosition;

    /** Overall Arrangement */
    private String overallArrangement;

    /** Corner type: LINK, MINIPROGRAM, H5, NATIVE */
    private String cornerType;

    /** Click jump URL */
    private String cornerUrl;

    /** Left Corner URL (alias for cornerUrl) */
    private String leftCornerUrl;

    /** URL type: LINK, MINIPROGRAM, H5, NATIVE */
    private String urlType;

    /** Miniprogram original ID / H5 page path / etc */
    private String urlContent;

    /** Authority Management */
    private String authorityManagement;

    /** Authority Management Content */
    private String authorityManagementContent;

    /** Num */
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
