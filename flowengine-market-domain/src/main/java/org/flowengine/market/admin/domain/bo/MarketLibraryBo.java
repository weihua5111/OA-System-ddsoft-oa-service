package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 文库 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketLibraryBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 名称 */
    @NotBlank(message = "名称不能为空")
    @Size(max = 100, message = "名称长度不能超过100个字符")
    private String name;

    /** 描述 */
    private String description;

    /** 封面图 */
    private String coverImage;

    /** 模块ID */
    private String moduleId;

    /** 栏目ID */
    private String columnId;

    /** 分类ID */
    private String classId;

    /** 标签(逗号分隔) */
    private String tags;

    /** 状态: 0-禁用 1-启用 */
    private Integer status;
}
