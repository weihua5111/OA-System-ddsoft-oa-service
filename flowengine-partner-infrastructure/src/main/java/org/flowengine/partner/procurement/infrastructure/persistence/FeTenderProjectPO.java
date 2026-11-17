package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 招标项目持久化对象（fe_tender_project，迁移 58）。20261117-chenweihua：雪花主键；附录未列 version ⇒ 无 @Version。
 * created_at date 列；milestones/lot_ids text 列 JSON 原样落库。零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_project")
public class FeTenderProjectPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String code;
    private String name;
    private String category;
    private String method;
    private BigDecimal budget;
    private BigDecimal estimate;
    private BigDecimal cap;
    private String status;
    private String orgId;
    private String orgName;
    private Integer planYear;
    private String owner;
    private LocalDate createdAt;
    private String description;
    private String milestones;
    private String lotIds;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}