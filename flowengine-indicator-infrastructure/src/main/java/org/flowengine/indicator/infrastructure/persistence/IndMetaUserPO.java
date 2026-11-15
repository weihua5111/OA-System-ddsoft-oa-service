package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 责任人清单持久化对象（ind_meta_user）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_meta_user")
public class IndMetaUserPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String role;

    private String unit;

    private String lastLogin;

    private Integer sortNo;

    private String tenantId;
}
