package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 合同成员实体
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_member")
public class SysContractMember implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;
    private String memberType;
    private Long userId;
    private String userName;
    private String userImage;
    private String office;
    private String post;
    private String status;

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

    // 20261104-chenweihua：member_type 取值与前端 ContractMemberType 对齐（0 参与人 / 1 抄送人 / 2 负责人），
    // 原先的 "member"/"cc" 前后端各存一套，详情页要再翻译一次；该表当前无存量数据，直接改常量。
    public static final String MEMBER_TYPE_PARTICIPANT = "0";
    public static final String MEMBER_TYPE_CC = "1";
    public static final String MEMBER_TYPE_PRINCIPAL = "2";
}

