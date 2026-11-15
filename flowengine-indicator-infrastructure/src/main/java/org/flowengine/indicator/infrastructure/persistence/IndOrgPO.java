package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 组织树持久化对象（ind_org）。id 是业务码（HQ/GD/...），种子与前端契约一致，
 * 故用 IdType.INPUT 由应用层赋值，不走雪花。
 */
@Data
@Accessors(chain = true)
@TableName("ind_org")
public class IndOrgPO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String name;

    private Integer level;

    private String parentId;

    private Integer sortNo;

    private String tenantId;

    private LocalDateTime createTime;
}