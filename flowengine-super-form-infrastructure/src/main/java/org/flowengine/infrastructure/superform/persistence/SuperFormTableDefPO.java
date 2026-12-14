package org.flowengine.infrastructure.superform.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** super_form_table_def 持久化对象（M4 super-form 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("super_form_table_def")
public class SuperFormTableDefPO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 绑定的 avue 表格配置ID（avue_config.id） */
    private Long configId;

    /** 该表格在超级表单域内的专属物理表名（fe_sf_tbl_&lt;configId&gt;） */
    private String tableName;

    /** 列定义快照 JSON 数组：[{prop,label,type,dbType}] */
    private String columnJson;

    /** 状态（0正常 1停用） */
    private String status;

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
