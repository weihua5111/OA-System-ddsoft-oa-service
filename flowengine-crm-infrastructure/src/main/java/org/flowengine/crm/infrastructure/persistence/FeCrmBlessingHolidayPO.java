package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261102-chenweihua
 * CRM 节假日清单持久化对象（fe_crm_blessing_holiday）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户。
 */
@Data
@Accessors(chain = true)
@TableName("fe_crm_blessing_holiday")
public class FeCrmBlessingHolidayPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String holidayName;

    private String dateType;

    private Integer dateMonth;

    private Integer dateDay;

    private String dateText;

    private String smsEnabled;

    /**
     * 短信祝福内容。
     * 20261102-chenweihua：updateStrategy 用 ALWAYS —— 默认的 NOT_NULL 策略会把 null 直接跳过，
     * 「关掉短信祝福并清空内容」就清不掉，库里留着旧文案。
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String smsContent;

    private String emailEnabled;

    /** 邮件祝福内容（同样需要能写 null，见短信内容上的说明） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String emailContent;

    /** 备注（同样需要能写 null，见短信内容上的说明） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;

    private Integer sortOrder;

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
