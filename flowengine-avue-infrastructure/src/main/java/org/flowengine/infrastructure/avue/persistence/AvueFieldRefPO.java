package org.flowengine.infrastructure.avue.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** avue_field_ref 持久化对象（M4 avue 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("avue_field_ref")
public class AvueFieldRefPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String configId;

    /** 列的 prop，与 option.column.prop 对应 */
    private String fieldProp;

    /** dict=数据字典 table=物理表 form=表单字段 */
    private String refType;

    /** JSON：{source,labelField,valueField,filterField,filterValue} */
    private String refConfig;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
