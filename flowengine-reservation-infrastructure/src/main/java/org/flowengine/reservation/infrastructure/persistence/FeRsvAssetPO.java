package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvAsset 持久化对象（fe_rsv_asset）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_asset")
public class FeRsvAssetPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String assetNo;

    private String assetName;

    private String categoryPath;

    private String model;

    private String brand;

    private String location;

    private Long deptId;

    private Long ownerUserId;

    private LocalDateTime warrantyEnd;

    private String maintCycle;

    private String status;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
