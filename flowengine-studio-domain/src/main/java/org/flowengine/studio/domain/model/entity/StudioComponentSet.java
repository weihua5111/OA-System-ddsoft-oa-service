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
import java.time.LocalDateTime;

/**
 * Studio 组件集（变体矩阵容器）
 * <p>
 * 对应数据库表 studio_component_set。一个组件集管理若干主组件（即变体成员），
 * 变体轴定义如 {"Size":["S","M","L"],"State":["Default","Hover"]} 共 6 个成员。
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_component_set")
public class StudioComponentSet implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 组件集名称 */
    private String setName;

    /** 变体轴定义 JSON 字符串：{"Size":["S","M","L"]} */
    private String variantAxes;

    /** 变体成员排列方式 JSON 字符串：{gap,pad} */
    private String layout;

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
