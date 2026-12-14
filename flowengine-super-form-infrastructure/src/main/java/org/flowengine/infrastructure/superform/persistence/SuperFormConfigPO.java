package org.flowengine.infrastructure.superform.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** super_form_config 持久化对象（M4 super-form 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("super_form_config")
public class SuperFormConfigPO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 配置名称（超级表单实例自身的名称，便于列表识别与管理） */
    private String configName;

    /** 主表表单：绑定的 formDesign 表单 ID */
    private Integer mainFormId;

    /** 标题字段：取自主表表单的字段名 */
    private String titleField;

    /** 折叠字段：取自主表表单的字段名列表（多选，逗号分隔） */
    private String collapseField;

    /** 搜索字段：取自主表表单的控件标题列表（多选，逗号分隔） */
    private String searchField;

    /** 列表字段：取自主表表单的控件标题列表（多选，逗号分隔） */
    private String listField;

    /** 选择表格：绑定的 avue_config 配置 ID 列表（多选，逗号分隔） */
    private String tableId;

    /** 绑定业务：业务类型编码列表（多选，逗号分隔） */
    private String bindBusiness;

    /** 实例详情页顶部的标题栏是否显示（1显示 0不显示） */
    private String showTitle;

    /** 是否开启评论（1开启 0关闭） */
    private String commentEnabled;

    /** 评论标签（逗号分隔） */
    private String commentTags;

    /** 默认协作人（用户 ID 逗号分隔） */
    private String defaultCollaborator;

    /** 默认负责人（用户 ID） */
    private String defaultOwner;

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

    /** 逻辑删除标志（0存在 1删除），仓储层显式条件处理，不用 @TableLogic */
    private String delFlag;
}
