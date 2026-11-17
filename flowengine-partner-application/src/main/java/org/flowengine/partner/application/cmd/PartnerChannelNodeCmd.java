package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 渠道结构节点新增/修改入参（契约 03 卷通用资源 channelTree / 附录 A.33）。
 * 20261116-chenweihua：树形资源；修改时 parentId 不可变更（服务层以存量为准）；
 * children 由服务端组装，不收客户端入参。归属缺省取当前登录人。
 */
@Data
public class PartnerChannelNodeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 父节点 id（可空＝根节点） */
    private Long parentId;

    /** 节点名称（必填） */
    private String name;

    /** 层级（必填，如 大区/省区/城市） */
    private String level;

    /** 区域（必填） */
    private String region;

    /** 金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
