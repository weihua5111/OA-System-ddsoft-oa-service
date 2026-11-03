package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.time.LocalDateTime;

/**
 * 20261102-chenweihua
 * CRM 自动祝福配置持久化对象（fe_crm_blessing_config）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户。
 *
 * <p><b>customer_filters 是 jsonb 列</b>：库侧用 String 承接并挂 JsonbTypeHandler ——
 * MyBatis 默认按 character varying 绑参，PG 的 jsonb 列不接收 varchar 会直接报错。
 */
@Data
@Accessors(chain = true)
@TableName("fe_crm_blessing_config")
public class FeCrmBlessingConfigPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String configKind;

    private String scopeType;

    /** 客户属性筛选条件（jsonb，存 JSON 对象文本） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String customerFilters;

    private String contactMode;

    private String smsEnabled;

    /**
     * 短信内容。
     * 20261102-chenweihua：updateStrategy 用 ALWAYS —— 默认的 NOT_NULL 策略会把 null 直接跳过，
     * 「关掉短信祝福并清空内容」就清不掉，库里留着旧文案，
     * 页面显示「已关闭」但内容还在，界面上自相矛盾。
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String smsContent;

    private String emailEnabled;

    /** 发件人邮箱（同样需要能写 null，见短信内容上的说明） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String senderEmail;

    /** 邮件标题（同样需要能写 null，见短信内容上的说明） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String emailTitle;

    /** 邮件正文（同样需要能写 null，见短信内容上的说明） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String emailContent;

    /** 发送时间（同样需要能写 null，见短信内容上的说明） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sendTime;

    private String enabled;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
