package org.flowengine.superform.domain.model.entity;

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
import java.util.List;

/**
 * 超级表单实例实体
 * <p>
 * 一条记录 = 按某个配置实际造出来的一份超级表单。它是实例的聚合根：
 * 主表表单数据本身不存这里（复用 formDesign 的 fe_frm_* 物理表，本实体只持有其 biz_key），
 * 各业务 tab 的记录也不存这里（存 super_form_instance_record，由本实体聚合）。
 * <p>
 * 超级表格 tab 的行数据落在专属物理表 fe_sf_tbl_&lt;configId&gt;，
 * 不写入任何现有表，见 SuperFormTableDef。
 *
 * 20261108-chenweihua：新增超级表单实例实体，表结构见
 * script/ddl/postgresql/migrations/V20261108_01__super_form_instance.sql。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance")
public class SuperFormInstance implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，Jackson 序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属超级表单配置ID（super_form_config.id） */
    private Long configId;

    /** 主表表单数据在 fe_frm_* 物理表中的业务键 */
    private String bizKey;

    /** 实例标题快照（取配置中的标题字段值，无值时回落为配置名称） */
    private String title;

    /** 状态（0正常 1停用） */
    private String status;

    /**
     * 负责人（用户 ID）。
     * <p>
     * 20261108-chenweihua：默认取创建人，可在实例上改。
     * 负责人与创建人一样有权编辑主表表单。
     */
    private String ownerId;

    /**
     * 协作人（用户 ID 逗号分隔）。
     * <p>
     * 20261108-chenweihua：协作人在各业务页签只能增删改查**自己创建**的数据，
     * 并且可以在评论区发言，但不能编辑主表表单。
     */
    private String collaboratorIds;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /**
     * 逻辑删除标志（0存在 1删除）
     * <p>
     * 与 SuperFormConfig 保持一致：不使用 @TableLogic——本项目的 MybatisPlusConfig 手动创建
     * SqlSessionFactory，全局 logic-delete-field 配置可能未被 MP 自动装配读取，
     * 改为在 Repository 层用 LambdaUpdateWrapper 显式处理逻辑删除。
     */
    private String delFlag;

    /** 聚合的 tab 业务记录（task/schedule/goal/info），仅在详情查询时装载 */
    @TableField(exist = false)
    private List<SuperFormInstanceRecord> records;
}
