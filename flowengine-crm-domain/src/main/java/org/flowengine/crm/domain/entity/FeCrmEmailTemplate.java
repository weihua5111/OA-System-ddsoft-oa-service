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
 * CRM 邮件模板（BP-07）。
 *
 * <p>20261102-chenweihua：对应原型《邮件模板》列表 ——
 * 列是「模板标题 / 模板分类 / 创建人员 / 创建时间 / 操作」，
 * 新建面板里除标题外还有一段富文本「模板正文」。
 *
 * <p><b>标题上限 20 字</b>是原型的硬约束（「请填写邮件标题，不能超过20个字」）。
 */
@Data
@Accessors(chain = true)
public class FeCrmEmailTemplate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 模板标题 */
    private String templateTitle;

    /** 模板正文（富文本） */
    private String templateContent;

    /** 所属分类 id（对应 FeCrmTemplateCategory.id，category_type = email） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 所属分类名称（冗余，列表页直接读） */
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
