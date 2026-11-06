package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 纠纷证据材料实体
 *
 * <p>20261106-chenweihua 证据文件复用 {@code POST /system/contract/file/upload} 落盘
 * （FileSecurityValidator 校验 + 魔数防护 + UUID 存盘名），本表只登记文件的业务元数据：
 * 证据名称、类型、描述、是否关键证据，以及上传人/上传日期（取登录态）。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_evidence")
public class SysContractEvidence implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 证据类型：合同文件 */
    public static final String TYPE_CONTRACT = "contract";

    /** 证据类型：往来函件 */
    public static final String TYPE_LETTER = "letter";

    /** 证据类型：发票票据 */
    public static final String TYPE_INVOICE = "invoice";

    /** 证据类型：照片影像 */
    public static final String TYPE_PHOTO = "photo";

    /** 证据类型：录音录像 */
    public static final String TYPE_RECORD = "record";

    /** 证据类型：其他 */
    public static final String TYPE_OTHER = "other";

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long disputeId;

    /** 冗余合同ID：删合同时按它级联清理（同工单回复列的设计口径） */
    private Long contractId;

    private String evidenceName;

    /** contract|letter|invoice|photo|record|other */
    private String evidenceType;

    private String description;

    /** 文件路径（/profile/upload/... 相对地址，复用合同附件上传） */
    private String filePath;

    private String fileName;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 是否关键证据 */
    private Boolean isKeyEvidence;

    private Long uploaderId;
    private String uploaderName;
    private LocalDate uploadDate;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String remark;

    // ==================== 派生字段（不入库） ====================

    /** 证据类型中文名 */
    @TableField(exist = false)
    private String evidenceTypeName;
}