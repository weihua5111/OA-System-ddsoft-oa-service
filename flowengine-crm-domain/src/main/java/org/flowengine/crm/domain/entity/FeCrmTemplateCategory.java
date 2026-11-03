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
 * CRM 模板分类（BP-07）。
 *
 * <p>20261102-chenweihua：短信模板与邮件模板共用一张分类表，
 * 用 {@code categoryType} 区分渠道 —— 原型两个《分类管理》面板同构，
 * 分类名两边还会重名，拆两张表会立刻分叉出两套 CRUD 与两套前端页面。
 *
 * <p><b>本实体是纯 JavaBean</b>：表映射注解只在基础设施侧出现（规范 R1/R2）。
 */
@Data
@Accessors(chain = true)
public class FeCrmTemplateCategory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 分类名称 */
    private String categoryName;

    /** 分类类型：sms 短信模板 / email 邮件模板 */
    private String categoryType;

    /** 是否启用：1 启用 / 0 停用（停用后不在新建模板的下拉里出现） */
    private String enabled;

    /** 备注 */
    private String remark;

    /** 同级排序号 */
    private Integer sortOrder;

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
