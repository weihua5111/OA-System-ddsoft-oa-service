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
 * 超级表单配置实体
 * <p>
 * 对应数据库表 super_form_config，用于把「主表表单(formDesign) + 选择表格(avue_config)」
 * 两个既有模块按业务语义组合成一个可复用的超级表单实例。
 * 配置项（主表表单 / 标题字段 / 折叠字段 / 选择表格 / 绑定业务）仅落库引用 ID、字段名与业务编码，
 * 展示层名称由前端用各自的下拉数据源反查，避免跨域仓储耦合。
 *
 * 20261107-chenweihua：本类为新增超级表单配置模块实体，表结构见
 * script/ddl/postgresql/migrations/V20261107_07__super_form_config.sql。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_config")
public class SuperFormConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，Jackson 序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 配置名称（超级表单实例自身的名称，便于列表识别与管理） */
    private String configName;

    /** 主表表单：绑定的 formDesign 表单 ID（/admin/formDesign 的表单列表） */
    private Integer mainFormId;

    /** 标题字段：取自主表表单的字段名（/admin/formDesign/getFormFields） */
    private String titleField;

    /** 折叠字段：取自主表表单的字段名列表（多选，逗号分隔，/admin/formDesign/getFormFields） */
    private String collapseField;

    /** 选择表格：绑定的 avue_config 配置 ID 列表（多选，逗号分隔，/avue/config 列表） */
    private String tableId;

    /** 绑定业务：业务类型编码列表（多选，逗号分隔；task=任务 schedule=日程 goal=目标 info=信息文章） */
    private String bindBusiness;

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

    /**
     * 逻辑删除标志（0存在 1删除）
     * <p>
     * 不使用 @TableLogic 注解——本项目的 MybatisPlusConfig 手动创建 SqlSessionFactory，
     * 全局 logic-delete-field 配置可能未被 MP 自动装配读取，导致 @TableLogic 行为不确定。
     * 改为在 Repository 层用 LambdaUpdateWrapper 显式处理逻辑删除，确保跨版本兼容。
     */
    private String delFlag;
}
