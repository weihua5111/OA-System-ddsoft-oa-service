package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * fe_partner_pos_import 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：import_time 为 varchar(10) 文本列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_pos_import")
public class FePartnerPosImportPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long partnerId;
    private String period;
    private String fileName;
    private Integer totalRows;
    private Integer successRows;
    private Integer errorRows;
    private String status;
    private String importTime;
    private String parseNote;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    private String remark;
    private String delFlag;
    @Version
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
