package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Studio 评论
 * <p>
 * 对应数据库表 studio_comment。支持两种定位方式：
 * 1. 绑定到节点（nodeId 非空）—— 画布上的评论钉
 * 2. 绑定到画布坐标（posX / posY）—— 空白处留言
 * 通过 parentId 自关联实现回复，一条顶层评论 + 若干回复构成一个会话。
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_comment")
public class StudioComment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 所属页面ID */
    @JsonSerialize(using = ToStringSerializer.class)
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
    @JsonSerialize(using = ToStringSerializer.class)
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
