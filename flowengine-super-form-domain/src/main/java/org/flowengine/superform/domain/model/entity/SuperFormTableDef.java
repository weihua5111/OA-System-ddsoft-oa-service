package org.flowengine.superform.domain.model.entity;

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
 * 超级表格定义实体
 * <p>
 * 绑定的是 avue 表格，但超级表格的行数据不写入 avue 的物理表、也不复用 fe_avue_binding。
 * 本实体把 avue 配置的列结构快照固化到超级表单域，并指定该表格在超级表单域内的专属物理表名
 * （fe_sf_tbl_&lt;configId&gt;），行数据由应用层动态建表后直接读写。
 * <p>
 * 为什么要快照而不是每次去解析 avue 配置：avue 配置随时可改，若运行时实时解析，
 * 已建实例的列会跟着变，历史数据错位。快照让实例的行表在首次使用时一次性固化。
 *
 * 新增超级表格定义实体。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_table_def")
public class SuperFormTableDef implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，Jackson 序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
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

    /** 快照固化缺省：状态/删除标志落 0，创建与更新人/时间一致（主键由应用层雪花生成后传入） */
    public SuperFormTableDef initForCreate(Long id, Long configId, String tableName,
                                           String columnJson, String createBy) {
        return setId(id)
                .setConfigId(configId)
                .setTableName(tableName)
                .setColumnJson(columnJson)
                .setStatus("0")
                .setCreateBy(createBy)
                .setCreateTime(LocalDateTime.now())
                .setUpdateBy(createBy)
                .setUpdateTime(LocalDateTime.now())
                .setDelFlag("0");
    }
}
