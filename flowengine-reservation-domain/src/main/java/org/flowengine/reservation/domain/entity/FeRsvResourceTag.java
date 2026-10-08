package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 资源标签（派单能力匹配主数据）。
 * 20261007-chenweihua：对应 fe_rsv_resource_tag。
 * skill 技能 / region 区域 / level 等级三类标签挂在 fe_rsv_resource 上，
 * 派单侧按 (tag_type, tag_value) 直接匹配「谁有能力承接这个单」。
 * 注意本表<b>没有 del_flag 与审计时间字段</b>（DDL 即如此）：标签是资源的
 * 附属描述，删标签 = 删事实，不需要软删，跟随资源主档的生命周期即可。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_resource_tag")
public class FeRsvResourceTag implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 资源主键 fe_rsv_resource.id */
    private Long resourceId;

    /** 标签类型：skill / region / level（约定值，扩展时在此追加） */
    private String tagType;

    /** 标签值：如「java」「campus-a」「senior」 */
    private String tagValue;
}