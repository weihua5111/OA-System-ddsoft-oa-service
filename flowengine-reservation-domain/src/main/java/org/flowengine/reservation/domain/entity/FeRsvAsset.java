package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 资产 / 设备（轻量 CMDB）。
 * 20261007-chenweihua：对应 fe_rsv_asset。报修与维修场景都要落到具体资产上，
 * 「打印机不出纸」这种描述无法定位，「3 楼东侧 HP-M427 打印���不出纸」才能。
 *
 * <p><b>刻意只做轻量</b>：不建模完整的资产台账（不引入折旧、盘点、折旧残值等财务属性），
 * 只保留「报修单要能指向一个东西」的最小字段集。
 * 完整 CMDB 是独立课题，硬塞进来会让本表在两个方向上都不够用。
 *
 * <p><b>维保到期（warranty_end）为什么放这里</b>：设备在保期内报修与过保报修的处理路径不同
 * （在保走厂商、过保走内部或收费），这个判断要在报修受理时就能读到，
 * 因此不能等到维修时才关联查询。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_asset")
public class FeRsvAsset implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 资产编号，全局唯一（部分唯一索引 uk_rsv_asset_no），人工可读，如 BD-3F-0012 */
    private String assetNo;

    private String assetName;

    /**
     * 分类路径，如 {@code 办公设备/打印设备/激光打印机}。
     * 用冗余路径字符串而非父子表，是因为资产分类树只用于筛选而极少变动，
     * 冗余一列换掉一次自连接，在几千条资产的量级上明显更划算。
     */
    private String categoryPath;

    /** 型号规格 */
    private String model;

    /** 品牌 */
    private String brand;

    /** 物理位置，如「行政楼 3 层东侧」 */
    private String location;

    /** 归属部门 */
    private Long deptId;

    /** 责任人 */
    private Long ownerUserId;

    /** 维保到期时间；在保期内报修走厂商，过保后走内部或收费 */
    private LocalDateTime warrantyEnd;

    /**
     * 维护周期：none 不做定期维护 / daily / weekly / monthly / quarterly / yearly。
     * 巡检计划生成时用它作为频次默认值——资产上写"每季度保养"，
     * 比在每个计划里各写一遍更不容易漏。
     */
    private String maintCycle;

    /** 状态：0 在用 / 1 停用 / 2 报废 */
    private String status;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /**
     * 是否已过保。
     *
     * @param warrantyEnd 维保到期时间，为空视为无维保记录（按不过保处理）
     * @param now          当前时间，由调用方传入而非内部取，便于测试与业务时点回溯
     */
    public boolean outOfWarranty(LocalDateTime now) {
        return warrantyEnd != null && warrantyEnd.isBefore(now);
    }
}