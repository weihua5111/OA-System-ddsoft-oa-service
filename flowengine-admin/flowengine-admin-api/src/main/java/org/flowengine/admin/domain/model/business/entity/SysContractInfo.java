package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 合同信息实体
 * 参考oa-jees… jeespring-contract合同管理模块
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_info")
public class SysContractInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;
    private String no;
    private String type;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String autoTime;
    private String paymentType;
    private BigDecimal contractMoney;
    private LocalDateTime signTime;
    private Integer signStatus;
    private String purchase;
    private String gist;
    private Long principal;
    private String principalName;
    private String principalImage;
    private String principalOffice;
    private String principalPost;
    private String belongProject;
    private Long parentId;
    private String orderTable;
    private String partyA;
    private String partyB;
    private String partyC;
    private String partyD;
    private String content;
    private String important;
    private String related;
    private String reminder;
    private String status;
    private BigDecimal gathering;
    private BigDecimal payment;
    private String contractId;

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

    public static final String STATUS_RUNNING = "0";
    public static final String STATUS_FINISHED = "1";
    public static final String STATUS_TERMINATED = "2";
}

