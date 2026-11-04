package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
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
    // 20261104-chenweihua principal 取 Long：库里该列实测 bigint，声明成 String 时 PgJDBC
    // 按 varchar 送参，写入直接报「column principal is of type bigint」。
    // 出参仍由全局 Jackson 把 Number 转 String，前端照旧当用户ID字符串用，契约不变。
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

    // ==================== 20261104-chenweihua 提醒设置族 ====================
    // 新建合同页的提醒设置是一组扁平字段，若按类型拆到 sys_contract_reminder 多行存，
    // 查详情要 join、保存要逐类型 upsert；平铺进主表省掉一次查询与一段循环写库。
    // 列定义见 V20261104_07__sys_contract_module.sql，存量提醒表保持不动（无数据无引用）。
    private Integer beforeDay;
    private String beforeCautionMember;
    private String beforeNum;
    private String out;
    private String outCautionMember;
    private String outNum;
    private String quality;
    private Integer qualityCount;
    private String qualityUnit;

    /** 质保开始日期：前端日期控件以 yyyy-MM-dd 纯日期往返，用 LocalDate 才不会把时间部分带进表单 */
    private LocalDate qualityStartDate;

    private Integer qualityNum;
    private String qualityMember;
    private String receipt;
    private String verification;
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

    // 20261104-chenweihua 状态字典以后端为准与前端统一（前端 types.ts 的合同状态标签
    // 就是这 6 档），原先的三态 0履行中/1完成/2终止 会让列表页标签错位。
    // 库里该表当前 0 行，改常量取值无需数据迁移。
    public static final String STATUS_DRAFT = "0";
    public static final String STATUS_RUNNING = "1";
    public static final String STATUS_BREACHED = "2";
    public static final String STATUS_EXPIRED = "3";
    public static final String STATUS_FINISHED = "4";
    public static final String STATUS_ARCHIVED = "5";
}

