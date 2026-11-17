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
 * 帮助中心（契约 06 卷 §6.8，表 fe_tender_help，附录 PortalHelpItem）。
 * 20261117-chenweihua：对外形状 label/desc/link（附录无 id，服务层映射视图剔除内部 id）。
 * desc 对外字段名，DB 列名 description（避 SQL 保留字），converter 映射。
 */
@Data
@Accessors(chain = true)
public class FeTenderHelp implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String label;

    /** 帮助说明（DB 列 description） */
    private String desc;

    private String link;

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