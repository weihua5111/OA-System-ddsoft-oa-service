package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 联系方式持久化对象（06 卷 §6.8.1；表 fe_tender_contact）。单行配置。
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_contact")
public class FeTenderContactPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 服务热线 */
    private String hotline;

    /** 邮箱 */
    private String email;

    /** 地址 */
    private String address;

    /** 服务时间 */
    private String hours;

    /** 备注说明 */
    private String note;

    /** 备注 */
    private String remark;

    /** 删除标志（0 存在 1 删除） */
    private String delFlag;

    /** 租户编号 */
    private String tenantId;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}