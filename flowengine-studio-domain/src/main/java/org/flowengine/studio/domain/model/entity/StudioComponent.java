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
 * Studio 组件定义（主组件）
 * <p>
 * 对应数据库表 studio_component。画布上的主组件节点通过 mainNodeId 关联到此表，
 * 实例节点只存 componentId + 覆盖差异（overrides），渲染时惰性展开，不存副本。
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_component")
public class StudioComponent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 所属组件集ID（无变体时为 null） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long setId;

    /** 组件名称 */
    private String componentName;

    /** 主组件对应的画布节点 ID（字符串，不是数据库主键） */
    private String mainNodeId;

    /** 变体轴取值 JSON 字符串：{"Size":"M","State":"Hover"} */
    private String variantValues;

    /** 暴露给实例的属性定义 JSON 数组字符串 */
    private String propDefs;

    /** 描述 */
    private String description;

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
