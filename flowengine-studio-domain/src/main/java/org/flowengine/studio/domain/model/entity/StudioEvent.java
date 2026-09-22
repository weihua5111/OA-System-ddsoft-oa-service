package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Studio 事件（页面事件 + 组件事件）
 * <p>
 * 对应表 studio_event。动作链整段 JSON 存 actions，不拆子表。
 * 列名 trigger 在 PG 为保留字，映射时必须双引号包裹。
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_event")
public class StudioEvent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属项目 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 所属页面 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long pageId;

    /** 组件节点 ID；页面事件为空串 */
    private String nodeId;

    /** page / component */
    private String scope;

    /**
     * 触发器枚举。
     * PG 列名 trigger 需引用标识符，否则 SQL 会把 TRIGGER 当关键字。
     */
    @TableField("\"trigger\"")
    private String trigger;

    /** delay 毫秒 / 键码等，可空 */
    private String triggerParam;

    /** 动作链 JSON 文本 */
    private String actions;

    /** 同对象下顺序 */
    private Integer sortNo;

    /** 1 启用 / 0 禁用 */
    private String enabled;

    /** 乐观锁 */
    private Integer revision;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    /**
     * 前端临时 ID（不落库）。
     * 新增时客户端带 nextId，保存后用雪花 id 回写内存模型。
     */
    @TableField(exist = false)
    private String tempId;
}
