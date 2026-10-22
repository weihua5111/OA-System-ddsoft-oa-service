package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 合同用印登记 PO（新表 fe_oa_contract_seal，一期新建）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("fe_oa_contract_seal")
public class ContractSealPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    @TableField("contract_id")
    private Long contractId;

    /** official 公章 / contract 合同章 / legal 法人章 / finance 财务章 / electronic 电子章 */
    @TableField("seal_type")
    private String sealType;

    @TableField("seal_name")
    private String sealName;

    /** 用印份数 */
    @TableField("copies")
    private Integer copies;

    @TableField("purpose")
    private String purpose;

    @TableField("applicant")
    private String applicant;

    @TableField("applicant_name")
    private String applicantName;

    @TableField("custodian")
    private String custodian;

    @TableField("custodian_name")
    private String custodianName;

    @TableField("apply_time")
    private LocalDateTime applyTime;

    @TableField("seal_time")
    private LocalDateTime sealTime;

    @TableField("scene_photo_url")
    private String scenePhotoUrl;

    /** pending 待用印 / sealed 已用印 */
    @TableField("status")
    private String status;

    @TableField("remark")
    private String remark;

    @TableField("create_by")
    private String createBy;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_by")
    private String updateBy;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableField("del_flag")
    private String delFlag;
}
