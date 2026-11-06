package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261026-chenweihua
 * CRM 客户关怀持久化对象（fe_crm_customer_care）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在基础设施侧，领域实体保持纯 JavaBean。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户；
 * 若实体自带 tenant_id，拦截器会跳过（避免同一列被指定两次），
 * 那就得由应用层保证写进去的租户号与当前租户一致 —— 与其两处维护，不如交给拦截器。
 */
@Data
@Accessors(chain = true)
@TableName("fe_crm_customer_care")
public class FeCrmCustomerCarePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long customerId;

    private String customerName;

    private Long contactId;

    private String contactName;

    /**
     * 归属人：冗余自关联客户的 owner_id。
     * 20261106-chenweihua（审计 C-2）：关怀提醒的归属就是「这个客户归谁」，
     * 本表原先没有这一列，列表想按人收敛也没有列可筛，只能全量放出去。
     * 公海客户没有归属人，这里留空 —— 非超管看不到，是预期行为。
     */
    private Long ownerId;

    /** 归属部门：同样冗余自客户，供「下属的」口径按部门收敛 */
    private Long deptId;

    private LocalDate birthday;

    private String careType;

    private String status;

    /**
     * 处理时间。
     * 20261026-chenweihua：updateStrategy 用 ALWAYS —— 默认的 NOT_NULL 策略会把 null 直接跳过，
     * 「撤销处理」要把处理时间、处理人清空才能真正写回数据库，
     * 否则状态退回未处理了，处理痕迹还留在行上，界面上自相矛盾。
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime handleTime;

    /** 处理人 id（同样需要能写 null，见处理时间上的说明） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long handleUserId;

    /** 处理人姓名（同样需要能写 null，见处理时间上的说明） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String handleUserName;

    private String wishContent;

    private String sendChannel;

    /**
     * 接收号码或邮件地址（BP-07）。
     * 20261102-chenweihua：updateStrategy 用 ALWAYS —— 撤销处理要把这一列清空，
     * 默认的 NOT_NULL 策略会把 null 跳过，于是「撤销了但还留着上次发到哪个地址」。
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String receiver;

    /** 发送状态：sent 发送成功 / failed 发送失败；null 表示没有发送结果（同样需要能写 null） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sendStatus;

    private String remark;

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
