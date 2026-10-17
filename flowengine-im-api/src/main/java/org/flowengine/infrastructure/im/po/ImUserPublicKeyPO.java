package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * IM 用户公钥持久化对象（对应表 im_user_public_key）
 *
 * <p>20261016-chenweihua：原映射写的是 fe_im_user_public_key 且带有表里并不存在的
 * key_type 列，写入必失败；此处按实际表结构逐列对齐，多一列少一列都会让
 * MyBatis-Plus 生成非法 SQL。</p>
 *
 * @author chenweihua
 * @date 2026-10-16
 */
@Data
@TableName("im_user_public_key")
public class ImUserPublicKeyPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 表中是 varchar(64)，这里跟着用 String：用户标识未必是纯数字，
     * 声明成 Long 遇到非数字 id 会直接抛 NumberFormatException。
     */
    private String userId;

    private String publicKey;

    private Integer status;

    private Boolean isActive;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /**
     * 逻辑删除标记（int2 NOT NULL）。
     *
     * <p>原字段 keyType 已删除：表中没有该列，而 MyBatis-Plus 会把每个字段都拼进
     * INSERT，多一个字段就是多一列，报「列 key_type 不存在」。</p>
     */
    private Integer isDeleted;

    /**
     * 租户编号（varchar NOT NULL）。
     *
     * <p>由 TenantColumnBootstrap 给所有未排除表补齐；本表未在 tenant.excludes 中，
     * 租户拦截器会给读写强加 tenant_id 条件，故实体必须显式赋值而不能依赖拦截器追加
     * （PlusTenantLineHandler.ignoreInsert 对已含该列的 INSERT 直接放行）。
     * 取值见 ImCloudSyncService#currentTenantId。</p>
     */
    private String tenantId;

    public void preInsert() {
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
        // 与表自身的列默认值保持一致（status 默认 1、is_active 默认 true）：
        // 这里若默认成 0/false，保存进去的公钥按「有效」查不到，等于写了却不可用。
        if (this.status == null) {
            this.status = 1;
        }
        if (this.isActive == null) {
            this.isActive = true;
        }
        // is_deleted 是 NOT NULL，缺值会让 INSERT 整条失败
        if (this.isDeleted == null) {
            this.isDeleted = 0;
        }
    }
}
