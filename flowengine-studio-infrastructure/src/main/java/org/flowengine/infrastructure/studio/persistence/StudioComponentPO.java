package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_component 持久化对象（M4 studio B1 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_component")
public class StudioComponentPO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属项目ID */
    private Long projectId;

    /** 所属组件集ID（无变体时为 null） */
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
