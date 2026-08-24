package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程模板PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_process_template")
public class ProcessTemplatePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 流程ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 流程名称 */
    private String name;

    /** 流程描述 */
    private String description;

    /** 封面图片 */
    private String cover;

    /** 分类标识 */
    private String category;

    /** 使用次数 */
    private Integer usageCount;

    /** 评分 */
    private Integer rating;

    /** 是否收藏 */
    private Boolean favorited;

    /** 节点数量 */
    private Integer nodeCount;

    /** 审批人数 */
    private Integer approvers;

    /** 创建时间 */
    private String createTime;

    /** 状态 */
    private String status;

    /** 创建用户ID */
    private String createUser;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime2;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标记 */
    @TableLogic
    private Integer delFlag;
}
