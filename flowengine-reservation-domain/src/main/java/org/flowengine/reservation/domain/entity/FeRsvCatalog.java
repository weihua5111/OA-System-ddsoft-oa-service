package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 场景配置包（整包序列化，导入即可复现一个完整场景）。
 * 20261007-chenweihua：D-1 补齐 /reservation/catalog/{page,save,remove}，对齐 §1.4 冻结契约。
 * 此前 fe_rsv_catalog 整张表没有实体 / 仓储 / 服务 / 控制器，后台「场景配置包」页 404。
 *
 * <p><b>pack 是场景级配置整包序列化</b>（jsonb），由导入/导出工具维护；后台管理页
 * （AdminCrud）只暴露 name 编辑，remark 字段前端发送但本表无对应列——
 * Jackson 绑定 FeRsvCatalog 时会静默丢弃未绑定字段，不影响落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_catalog")
public class FeRsvCatalog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    /** 配置包编码，NOT NULL；后台页不维护，新增时由服务层自动生成 */
    private String code;

    /**
     * 场景级配置整包（jsonb）。
     * 管理页不编辑此列，更新时由仓储保留存量 pack，避免被 null 覆盖。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String pack;

    /** 版本号，默认 1 */
    private Integer version;

    /** 引用次数，默认 0 */
    private Integer applyCount;

    /** 0 启用 / 1 停用 */
    private String status;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvScene#delFlag */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
