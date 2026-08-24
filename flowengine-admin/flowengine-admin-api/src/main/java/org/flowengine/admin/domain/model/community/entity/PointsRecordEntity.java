package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 积分流水实体 - 对应表 community_points_record
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_points_record")
public class PointsRecordEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 业务类型 */
    private String bizType;

    /** 关联业务ID（问题ID/回答ID） */
    private Long refId;

    /** 积分变动，正加负减 */
    private Integer delta;

    /** 变动前可用积分 */
    private Integer beforePoints;

    /** 变动后可用积分 */
    private Integer afterPoints;

    /** 备注 */
    private String remark;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;

    // ==================== 业务类型常量 ====================
    /** 悬赏冻结（提问者） */
    public static final String BIZ_REWARD_FREEZE = "REWARD_FREEZE";
    /** 悬赏结算给答主 */
    public static final String BIZ_REWARD_SETTLE = "REWARD_SETTLE";
    /** 悬赏退回（删除/取消） */
    public static final String BIZ_REWARD_REFUND = "REWARD_REFUND";
    /** 回答被采纳奖励答主 */
    public static final String BIZ_ANSWER_REWARD = "ANSWER_REWARD";
    /** 每日签到 */
    public static final String BIZ_DAILY_SIGN = "DAILY_SIGN";
    /** 管理员手动调整 */
    public static final String BIZ_ADMIN_ADJUST = "ADMIN_ADJUST";
}