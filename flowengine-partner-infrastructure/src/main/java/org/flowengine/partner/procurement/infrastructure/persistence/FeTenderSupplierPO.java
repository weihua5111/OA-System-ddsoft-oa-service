package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 投标供应商持久化对象（fe_tender_supplier，迁移 58）。20261117-chenweihua：categories/qualifications text JSON；
 * grade A/B/C/D；credit_score integer 0–100；blacklisted boolean（报名拦截源）。附录未列 version。零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_supplier")
public class FeTenderSupplierPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String name;
    private String shortName;
    private String categories;
    private String qualifications;
    private String grade;
    private Integer creditScore;
    private Boolean blacklisted;
    private String contact;
    private String orgType;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}