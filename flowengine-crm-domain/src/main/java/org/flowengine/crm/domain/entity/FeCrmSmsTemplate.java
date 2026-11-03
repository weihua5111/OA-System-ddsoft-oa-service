package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 短信模板（BP-07）。
 *
 * <p>20261102-chenweihua：对应原型《短信模板》列表 ——
 * 列是「模板内容 / 模板分类 / 创建人员 / 创建时间 / 操作」，
 * 所以这里只有「模板内容」一个业务列（邮件模板才有标题 + 正文两列，
 * 硬塞一张表会多出一堆恒为空的列）。
 *
 * <p><b>模板内容上限 65 字</b>是原型的硬约束（新建面板里写明
 * 「短信模板内容不能多于65个字」），超长在服务端拦，不靠前端计数。
 */
@Data
@Accessors(chain = true)
public class FeCrmSmsTemplate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 模板内容 */
    private String templateContent;

    /** 所属分类 id（对应 FeCrmTemplateCategory.id，category_type = sms） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 所属分类名称（冗余，列表页直接读，不回查分类表） */
    private String categoryName;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 版本号 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
