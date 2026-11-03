package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 模板分类（BP-07）。
 *
 * <p>20261102-chenweihua：原型《模板分类管理》面板的表头是 6 列 ——
 * 分类名称 / 模板数量 / 启用分类 / **创建人员** / **创建时间** / 操作，
 * 前端此前只画了前 3 列，后两列在这里补齐。
 *
 * <p>{@code templateCount} 是**按渠道分别统计**的：
 * 同一个分类名在短信库与邮件库里是两条分类，模板数也不同。
 */
@Data
@Schema(description = "模板分类")
public class CrmTemplateCategoryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "分类类型：sms / email")
    private String categoryType;

    @Schema(description = "分类类型文案")
    private String categoryTypeLabel;

    /**
     * 是否启用。
     *
     * <p><b>20261102-chenweihua：出参是 boolean</b> ——
     * 库里是 {@code char(1)} 的 '0' / '1'，但契约附录 A.2 规定「标志位 JSON 一律 boolean」，
     * 这条以前在本 VO 上漏了（出的是字符串），前端只能自己判 {@code dto.enabled === '1'} ——
     * 漏判一次开关就永远显示成「停用」，而且不报错。
     */
    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "该分类下的模板数（按分类类型分别统计）")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Long templateCount;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy;

    @Schema(description = "创建人员姓名")
    private String createByName;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
