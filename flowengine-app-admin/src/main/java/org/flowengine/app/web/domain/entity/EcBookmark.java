package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * 书签实体
 * <p>继承 BaseEntity 复用 createBy/createTime 等审计字段；tenantId 由租户插件填充，此处不声明。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_bookmark")
public class EcBookmark extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键，数据库序列自增 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    // ec_ 表按手册 DDL 建表：无 create_dept 列、create_by 为 varchar，
    // BaseEntity 的 Long 型审计字段与之不符（INSERT 会缺列或类型不匹配），
    // 参照 NewtabPageSettings 既有先例屏蔽，create_time/update_time 仍由基类填充
    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long updateBy;

    /** 所属用户，数据隔离依据，取 LoginHelper.getUserId() */
    private Long userId;

    /** 书签标题 */
    private String title;

    /** 书签地址 */
    private String url;

    /** 排序号，升序排列 */
    private Integer sortNo;

    /** 删除标志：0-正常 1-已删除，由 MyBatis-Plus 逻辑删除接管 */
    @TableLogic
    private Integer delFlag;
}
