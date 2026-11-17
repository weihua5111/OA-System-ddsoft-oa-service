package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 制度文件持久化对象（06 卷 §6.8.1；表 fe_tender_document）。对外形状无 id。effective 为 date。
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_document")
public class FeTenderDocumentPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花，内部） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 文件编号 */
    private String no;

    /** 文件名称 */
    private String name;

    /** 适用范围 */
    private String scope;

    /** 生效日期（yyyy-MM-dd） */
    private LocalDate effective;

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