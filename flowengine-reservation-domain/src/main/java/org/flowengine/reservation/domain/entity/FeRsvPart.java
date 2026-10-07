package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 配件 / 耗材。
 * 20261007-chenweihua：对应 fe_rsv_part。维修结果录入时按实际用量计费。
 *
 * <p><b>stock = -1 表示不管理库存</b>（DDL 注释已定）。
 * 用哨兵值而非加一个「是否管库存」字段，是为了不让人同时维护两个表达同一件事的列——
 * 那必然出现「勾了不管库存但 stock 填了 100」的矛盾数据。
 * 哨兵值虽然不优雅，但矛盾数据是实际会发生的事。
 *
 * <p><b>价格用 BigDecimal</b>：金额用 double 必然对不上账，
 * 差之毫厘的累计误差在月度汇总时会变成客服纠纷。
 *
 * <p><b>source 区分配件来源</b>：库存（自家备件）/ 采购（临时外购）/ 自带（客户自备）。
 * 三者要走的流程不同——库存件要扣库存、采购件要生成采购单、自带件不计价，
 * 混在一个字段里由前端判断，等于把业务规则散到前端。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_part")
public class FeRsvPart implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 配件编码，唯一（部分唯一索引 uk_rsv_part_code） */
    private String code;

    private String name;

    /** 规格，如「A4 70g 500 张/包」 */
    private String spec;

    /** 单位：个/件/套/包/米。计费与库存都依赖它，缺失会让汇总无从下手 */
    private String unit;

    /** 单价，见类注释为何用 BigDecimal */
    private BigDecimal price;

    /**
     * 库存数；-1 表示不管理库存，见类注释。
     * 不设下界约束是想保留「负库存」这个现实状态：
     * 盘点才发现少了零件时，记录负数比强行归零更接近真相。
     */
    private Integer stock;

    /** 来源：stock 库存 / purchase 采购 / customer 自带 */
    private String source;

    private String status;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /** 本配件是否需要扣减库存 */
    public boolean stockManaged() {
        return stock != null && stock >= 0;
    }
}