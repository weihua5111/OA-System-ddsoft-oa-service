package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_variable 持久化对象（M4 studio B3 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_variable")
public class StudioVariablePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;

    /** 页面变量所属页；全局为 null */
    private Long pageId;

    /** global / page */
    private String scope;

    private String name;

    /** 字符串化后的值 */
    private String value;

    /** text|number|boolean|color */
    private String valueType;

    private Integer sortNo;

    private Integer revision;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    /** 前端临时 ID（不落库），语义同 StudioEvent.tempId */
    @TableField(exist = false)
    private String tempId;
}
