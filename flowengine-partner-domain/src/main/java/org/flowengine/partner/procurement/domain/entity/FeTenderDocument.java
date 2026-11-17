package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 制度文件（契约 06 卷 §6.8，表 fe_tender_document，附录 PortalDocument）。
 * 20261117-chenweihua：对外形状 no/name/scope/effective（附录无 id，服务层映射视图剔除内部 id）。
 * effective 生效日期 yyyy-MM-dd。
 */
@Data
@Accessors(chain = true)
public class FeTenderDocument implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 文件编号 */
    private String no;

    private String name;

    /** 适用范围 */
    private String scope;

    /** 生效日期 yyyy-MM-dd */
    private String effective;

    @JsonIgnore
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