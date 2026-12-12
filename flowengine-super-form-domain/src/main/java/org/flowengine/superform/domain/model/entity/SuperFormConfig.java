package org.flowengine.superform.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.superform.domain.rule.SuperFormIdRules;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 超级表单配置实体
 * <p>
 * 对应数据库表 super_form_config，用于把「主表表单(formDesign) + 选择表格(avue_config)」
 * 两个既有模块按业务语义组合成一个可复用的超级表单实例。
 * 配置项（主表表单 / 标题字段 / 折叠字段 / 搜索字段 / 列表字段 / 选择表格 / 绑定业务）仅落库引用 ID、字段名与业务编码，
 * 展示层名称由前端用各自的下拉数据源反查，避免跨域仓储耦合。
 *
 * 本类为新增超级表单配置模块实体，表结构见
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

    /**
     * 搜索字段：取自主表表单的控件标题列表（多选，逗号分隔）
     * <p>
     * 决定实例列表页除固定「标题」外还有哪些字段可搜；为空表示只支持标题搜索。
     */
    private String searchField;

    /**
     * 列表字段：取自主表表单的控件标题列表（多选，逗号分隔）
     * <p>
     * 决定实例列表页除固定「标题」外还展示哪些业务列；为空表示列表只有标题列。
     */
    private String listField;

    /** 选择表格：绑定的 avue_config 配置 ID 列表（多选，逗号分隔，/avue/config 列表） */
    private String tableId;

    /** 绑定业务：业务类型编码列表（多选，逗号分隔；task=任务 schedule=日程 goal=目标 info=信息文章） */
    private String bindBusiness;

    /**
     * 实例详情页顶部的标题栏是否显示（1显示 0不显示）。
     * <p>
     * 浏览器批注要求「标题栏是否显示」做成配置开关，
     * 关掉时详情页不渲染标题那一行（表单、页签、评论区照常）。
     */
    private String showTitle;

    /**
     * 是否开启评论（1开启 0关闭）。
     * <p>
     * 关闭后实例详情页不渲染评论区，评论接口也应拒绝写入。
     */
    private String commentEnabled;

    /**
     * 评论标签（逗号分隔）：发表评论时的下拉选项。
     * <p>
     * 标签由配置维护，实例详情页评论区按它渲染下拉。
     */
    private String commentTags;

    /**
     * 默认协作人（用户 ID 逗号分隔）。
     * <p>
     * 新建实例时带入实例，之后可在实例上单独调整。
     */
    private String defaultCollaborator;

    /**
     * 默认负责人（用户 ID）。
     * <p>
     * 为空时新建实例的负责人就是创建人（默认新建人），
     * 配置里指定了才用配置的人。
     */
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

    /**
     * 逻辑删除标志（0存在 1删除）
     * <p>
     * 不使用 @TableLogic 注解——本项目的 MybatisPlusConfig 手动创建 SqlSessionFactory，
     * 全局 logic-delete-field 配置可能未被 MP 自动装配读取，导致 @TableLogic 行为不确定。
     * 改为在 Repository 层用 LambdaUpdateWrapper 显式处理逻辑删除，确保跨版本兼容。
     */
    private String delFlag;

    /** 创建实例的准入：配置停用（status=1）则拒绝 */
    public void requireEnabled() {
        if ("1".equals(status)) {
            throw new ServiceException("该超级表单配置已停用，无法创建实例");
        }
    }

    /** 创建实例的准入：必须绑定主表表单（mainFormId 为空则拒绝） */
    public void requireMainFormBound() {
        if (StringUtils.isBlank(mainFormId == null ? null : String.valueOf(mainFormId))) {
            throw new ServiceException("该配置未绑定主表表单，无法创建实例");
        }
    }

    /** 发表评论的准入：配置显式关闭评论（commentEnabled=0）则拒绝 */
    public void requireCommentEnabled() {
        if ("0".equals(commentEnabled)) {
            throw new ServiceException("该超级表单配置未开启评论");
        }
    }

    /**
     * 详情页是否显示标题栏：未显式置 0 即显示（配置缺失的兜底由应用层处理）。
     * 刻意不用 isXxx 命名：实体直接下发前端，isXxx 会被 Jackson 当作布尔属性覆盖同名字符串字段。
     */
    public boolean titleVisible() {
        return !"0".equals(showTitle);
    }

    /** 详情页评论区是否开放：未显式置 0 即开放（命名理由同 titleVisible） */
    public boolean commentAllowed() {
        return !"0".equals(commentEnabled);
    }

    /** 评论标签列表（逗号分隔，去空白、去空项、去重保序） */
    public List<String> commentTagList() {
        return SuperFormIdRules.splitDistinct(commentTags);
    }
}
