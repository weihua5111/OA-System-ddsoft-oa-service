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
import java.time.LocalDateTime;

/**
 * 用户锁屏实体
 * <p>passwordHash 仅存 BCrypt 哈希，任何 VO 不得携带该字段。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_user_lock")
public class EcUserLock extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键，数据库序列自增 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    // ec_ 表按手册 DDL 建表：无 create_dept 列、create_by 为 varchar，
    // BaseEntity 的 Long 型审计字段与之不符，参照 NewtabPageSettings 先例屏蔽
    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long updateBy;

    /** 所属用户，(user_id, tenant_id) 唯一 */
    private Long userId;

    /** 锁屏密码 BCrypt 哈希，禁止明文 */
    private String passwordHash;

    /** 锁屏状态：0-未锁 1-已锁 */
    private Integer isLock;

    /** 连续校验失败次数 */
    private Integer failCount;

    /** 最近一次失败时间 */
    private LocalDateTime lastFailTime;

    /** 删除标志：0-正常 1-已删除 */
    @TableLogic
    private Integer delFlag;
}
