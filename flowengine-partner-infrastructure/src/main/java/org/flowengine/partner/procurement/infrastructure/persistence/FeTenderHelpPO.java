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
 * 帮助中心持久化对象（06 卷 §6.8.1；表 fe_tender_help）。对外形状无 id；desc 列名 description（避保留字）。
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_help")
public class FeTenderHelpPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花，内部） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 帮助标签 */
    private String label;

    /** 帮助说明（对外字段 desc） */
    private String description;

    /** 跳转链接 */
    private String link;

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