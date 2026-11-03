package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 产品分类树节点。
 *
 * <p>20261031-chenweihua：原型《选择产品》左侧是一棵三级树，
 * 一次把整棵树给前端，前端本地展开/折叠 —— 比「点一级再发一次请求拿子级」少一半往返，
 * 分类主数据条数有限，整棵树一次给完没有压力。
 */
@Data
@Schema(description = "产品分类树节点")
public class CrmProductCategoryTreeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 分类 id（雪花 id，JSON 侧为字符串） */
    @Schema(description = "分类 id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 分类编号 */
    @Schema(description = "分类编号")
    private String categoryNo;

    /** 分类名称 */
    @Schema(description = "分类名称")
    private String categoryName;

    /** 层级：1 一级 / 2 二级 / 3 三级 */
    @Schema(description = "层级")
    private Integer categoryLevel;

    /** 子分类 */
    @Schema(description = "子分类")
    private List<CrmProductCategoryTreeVO> children = new ArrayList<>();
}
