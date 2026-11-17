package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 投标报名（契约 06 卷 §6.5，表 fe_tender_registration，附录 A.100.25 Registration）。
 * 20261117-chenweihua：status applied/qualifying/qualified/rejected；channel invited/public。
 * rejectReason 仅本人可见（服务层裁剪）；documents string[] 落 text 列。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderRegistration implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long lotId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 报名时间 yyyy-MM-dd HH:mm:ss */
    private String appliedAt;

    private String status;

    /** invited/public（定向邀请/公开报名） */
    private String channel;

    private String qualifyResult;

    private String rejectReason;

    /** 报名资料 string[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String documents;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long depositId;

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