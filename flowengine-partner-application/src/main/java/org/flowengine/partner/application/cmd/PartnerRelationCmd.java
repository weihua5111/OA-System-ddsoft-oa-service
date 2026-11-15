package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴间关系新增/修改入参（契约 01 卷资源 relation，附录 A.10）。
 * 20261115-chenweihua：字段以附录 A 为准；version 修改必带。remark 不在对外形状，不收。
 * 修改时 partnerId 不可变更，服务层以存量记录的 partnerId 为准。
 */
@Data
public class PartnerRelationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 主体伙伴 id（新建必带） */
    private Long partnerId;

    /** 关联伙伴 id（可为空：关联外部未建档主体） */
    private Long relatedPartnerId;

    /** 关联伙伴名称（冗余展示） */
    private String relatedName;

    /** partner_relation_type 枚举：equity / parent_child / same_legal / other */
    private String relationType;

    /** 关系描述（契约字段 desc） */
    private String desc;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
