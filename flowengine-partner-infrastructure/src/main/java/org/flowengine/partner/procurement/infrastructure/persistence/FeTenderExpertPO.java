package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 评标专家持久化对象（fe_tender_expert，迁移 58）。20261117-chenweihua：status active/idle/disabled；
 * draw_count 累计抽取次数（成功 +1）；avoid_history text JSON {supplierId,reason}[]。附录未列 version。零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_expert")
public class FeTenderExpertPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String name;
    private String org;
    private String major;
    private String title;
    private String status;
    private Integer drawCount;
    private String avoidHistory;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}