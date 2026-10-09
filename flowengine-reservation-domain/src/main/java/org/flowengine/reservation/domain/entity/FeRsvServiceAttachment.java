package org.flowengine.reservation.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务附件（用户点名的履约三表之一）。
 * 20261007-chenweihua：申请照片、服务过程拍照、结果凭证、评价截图四类共用本表，
 * 物理文件统一落 sys_oss（与项目既有文件体系一致，不自建存储），本表只存引用与业务归属。
 */
@Data
@Accessors(chain = true)
public class FeRsvServiceAttachment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long orderId;

    /** apply 申请 / service 服务 / result 结果 / review 评价 */
    private String bizType;

    /** 具体业务记录主键（如某条服务记录 id） */
    private Long bizId;

    /** sys_oss 主键 */
    private Long ossId;

    private String fileName;
    private String fileUrl;
    private String fileType;
    private Long fileSize;
    private Long uploadBy;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
