package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴标签新增/修改入参（契约 01 卷资源 tag，附录 A.12）。
 * 20261115-chenweihua：字段以附录 A 为准（name/color）；version 修改必带。remark 不在对外形状，不收。
 */
@Data
public class PartnerTagCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    /** 标签颜色（前端展示色值） */
    private String color;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}