package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 评标记录持久化对象（fe_tender_evaluation，迁移 58）。20261117-chenweihua：开标后预建；weights 拆四 numeric 列；
 * committee/scores/deviations text JSON；draw_seed 抽取种子（缺省 20261115）。report/draw_batch/draw_seed 可清空 ⇒ ALWAYS。
 * 附录未列 version。零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_evaluation")
public class FeTenderEvaluationPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long projectId;
    private Long lotId;
    private String method;
    private BigDecimal weightPrice;
    private BigDecimal weightTech;
    private BigDecimal weightCommercial;
    private BigDecimal weightDelivery;
    private String committee;
    private String scores;
    private String deviations;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String report;
    private String status;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String drawBatch;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer drawSeed;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}