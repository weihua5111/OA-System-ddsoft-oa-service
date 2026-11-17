package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 标段持久化对象（fe_tender_lot，迁移 58）。20261117-chenweihua：weights 拆四 numeric 列；截止带小时 timestamp。
 * 附录未列 version ⇒ 无 @Version。零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_lot")
public class FeTenderLotPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long projectId;
    private String lotNo;
    private String title;
    private Integer itemCount;
    private BigDecimal budget;
    private BigDecimal cap;
    private String evalMethod;
    private BigDecimal weightPrice;
    private BigDecimal weightTech;
    private BigDecimal weightCommercial;
    private BigDecimal weightDelivery;
    private LocalDateTime registerDeadline;
    private LocalDateTime bidDeadline;
    private String status;
    private Long winnerId;
    private BigDecimal awardAmount;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}