package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴分类新增/修改入参（契约 01 卷资源 category，附录 A.11）。
 * 20261115-chenweihua：HTTP 边界用独立命令对象，不直接绑领域实体（实体带审计列与逻辑删位）。
 * 字段以附录 A 为准：parentId/name/code/type/sort；version 修改必带。remark 不在对外形状，不收。
 */
@Data
public class PartnerCategoryCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 父分类 id（根节点为 null） */
    private Long parentId;

    private String name;

    /** 分类编码（同 type 内唯一） */
    private String code;

    /** partner_category_type 枚举：purchase / channel */
    private String type;

    /** 排序号 */
    private Integer sort;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}