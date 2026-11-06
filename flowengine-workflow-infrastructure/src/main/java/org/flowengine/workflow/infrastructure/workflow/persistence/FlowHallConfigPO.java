package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 流程「使用帮助（办事指南）」配置持久化对象，对应 fe_wf_hall_config 表。
 *
 * 依赖：JsonbTypeHandler
 * 被依赖：FlowHallConfigMapper / FlowHallConfigRepositoryAdapter
 * 约束：所有 jsonb 列以 String 承接原始 JSON 文本，结构解释发生在仓储适配器，PO 不做任何转型
 *
 * 20261104-chenweihua
 *
 * jsonb 列必须逐个标注 {@code typeHandler = JsonbTypeHandler.class}：
 * MyBatis 默认用 setString 绑定参数，而 PostgreSQL 的 jsonb 列不接受 character varying 参数，
 * 实测直接报「列的类型为 jsonb，但表达式的类型为 character varying」。
 * 该 handler 刻意没有注册成全局的 String 处理器，不写这一句就会劫持不到它。
 *
 * tenant_id 故意不在这里声明：多租户拦截器会在 INSERT 缺少该列时自动补上当前租户，
 * SELECT 也会自动追加过滤条件；实体自带 tenant_id 反而会让拦截器跳过、需要应用层自己保证一致。
 *
 * autoResultMap = true 让查询结果也走声明的 typeHandler，读取 jsonb 时行为与写入对称。
 */
@Data
@TableName(value = "fe_wf_hall_config", autoResultMap = true)
public class FlowHallConfigPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID */
    @TableField("definition_id")
    private String definitionId;

    /** 事项标题 */
    @TableField("title")
    private String title;

    /** 标签文案数组（jsonb） */
    @TableField(value = "tags", typeHandler = JsonbTypeHandler.class)
    private String tags;

    /** 头部键值项数组（jsonb） */
    @TableField(value = "meta_fields", typeHandler = JsonbTypeHandler.class)
    private String metaFields;

    /** 综合评分 */
    @TableField("score")
    private BigDecimal score;

    /** 评分旁说明文案 */
    @TableField("score_label")
    private String scoreLabel;

    /** 锚点导航数组（jsonb） */
    @TableField(value = "tabs", typeHandler = JsonbTypeHandler.class)
    private String tabs;

    /** 基本情况富文本 HTML；可含 span 内联字号/文字颜色样式 */
    @TableField("basic_info")
    private String basicInfo;

    /** 办理流程步骤数组（jsonb） */
    @TableField(value = "process_steps", typeHandler = JsonbTypeHandler.class)
    private String processSteps;

    /** 申请材料区块标题 */
    @TableField("materials_title")
    private String materialsTitle;

    /** 申请材料表头文案对象（jsonb） */
    @TableField(value = "material_headers", typeHandler = JsonbTypeHandler.class)
    private String materialHeaders;

    /** 申请材料行数组（jsonb） */
    @TableField(value = "materials", typeHandler = JsonbTypeHandler.class)
    private String materials;

    /** 受理条件区块标题 */
    @TableField("conditions_title")
    private String conditionsTitle;

    /** 是否同时显示办理条件与办理材料 */
    @TableField("conditions_enabled")
    private Boolean conditionsEnabled;

    /** 受理条件条目数组（jsonb） */
    @TableField(value = "conditions", typeHandler = JsonbTypeHandler.class)
    private String conditions;

    /** 收费区块标题 */
    @TableField("fee_title")
    private String feeTitle;

    /** 收费条目数组（jsonb） */
    @TableField(value = "fees", typeHandler = JsonbTypeHandler.class)
    private String fees;

    /** 设定依据区块标题 */
    @TableField("basis_title")
    private String basisTitle;

    /** 设定依据数组（jsonb） */
    @TableField(value = "basis_rows", typeHandler = JsonbTypeHandler.class)
    private String basisRows;

    /** 办理地点区块标题 */
    @TableField("location_title")
    private String locationTitle;

    /** 办理地点数组（jsonb） */
    @TableField(value = "locations", typeHandler = JsonbTypeHandler.class)
    private String locations;

    /** 常见问题数组（jsonb） */
    @TableField(value = "faqs", typeHandler = JsonbTypeHandler.class)
    private String faqs;

    /** 底部按钮配置对象（jsonb）：5 项文案 + enabled/helpEnabled 两个功能开关 */
    @TableField(value = "footer_buttons", typeHandler = JsonbTypeHandler.class)
    private String footerButtons;

    /** 咨询按钮绑定的用户ID */
    @TableField("consult_user_id")
    private String consultUserId;

    /** 咨询按钮绑定的用户姓名 */
    @TableField("consult_user_name")
    private String consultUserName;

    /** 删除标志：0-正常，1-已删除 */
    @TableLogic
    @TableField("del_flag")
    private Integer delFlag;

    /** 创建人 */
    @TableField("create_by")
    private String createBy;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField("update_by")
    private String updateBy;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}
