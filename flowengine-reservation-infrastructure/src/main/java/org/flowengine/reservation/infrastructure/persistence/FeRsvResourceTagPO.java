package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261009-chenweihua
 * 资源标签持久化对象（fe_rsv_resource_tag）。
 * 按规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，
 * 领域实体 FeRsvResourceTag 保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_resource_tag")
public class FeRsvResourceTagPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long resourceId;

    private String tagType;

    private String tagValue;
}
