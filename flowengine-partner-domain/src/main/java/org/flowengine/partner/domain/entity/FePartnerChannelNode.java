package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 渠道结构节点（契约 03 卷通用资源 channelTree / 附录 A.33，真源 demo/business.ts ChannelNode）。
 * 20261116-chenweihua：demo 树节点无 id，后端 CRUD 需要主键与父子关系，
 * 补 id/parentId 两个持久化字段（附录形状之外的最小增量，实现状态节注明）。
 * children 为服务组装的树形输出（叶子省略），不落库。owner 档独立归属。
 */
@Data
@Accessors(chain = true)
public class FePartnerChannelNode implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 父节点 id；null＝根节点 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    private String name;

    /** 层级（厂商/总代/一级/二级/终端，自由文本） */
    private String level;

    private String region;

    /** 渠道金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 树形输出：服务组装，叶子省略（NON_EMPTY），不落库 */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<FePartnerChannelNode> children;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}