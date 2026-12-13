package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_component_set 持久化对象（M4 studio B1 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_component_set")
public class StudioComponentSetPO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属项目ID */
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
