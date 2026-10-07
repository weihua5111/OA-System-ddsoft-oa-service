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
 * 表单定义（三段表单的 form-create rule）。
 * 20261007-chenweihua：对应 fe_rsv_form_def，form_content 直接存 form-create 的 rule JSON，
 * 前端拿到即可渲染，后端不做二次解释。
 *
 * <p><b>version 字段是硬要求，不是可选优化</b>：订单必须快照下单那一刻的表单版本。
 * 否则用户下单时填的是「姓名+电话」，管理员随后把表单改成「姓名+电话+证件号」，
 * 再去查看历史订单时按新定义渲染，缺字段导致详情页报错，
 * 且管理员无法看到当时的原始数据——历史数据的可还原性直接依赖这个字段。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_form_def")
public class FeRsvFormDef implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    /** 表单类型：apply 申请表单 / service 服务表单 / review 评价表单 */
    private String formType;

    /** 表单名称 */
    private String formName;

    /** form-create 的 rule JSON（字段定义、校验、联动） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String formContent;

    /**
     * 表单选项 JSON：与 rule 分离的运行时配置（如下拉选项来源、下拉数据源联动规则）。
     * 分开存是因为 rule 是"结构"、option 是"取值"，改选项（如新增一个下拉项）
     * 不应让表单版本号递增——否则每加一个下拉项都会让历史订单的表单版本失效。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String formOption;

    /**
     * 表单版本号。
     * 每次修改 form_content 时递增，订单快照记下当时的 version。
     * 只在 form_content 变化时递增，form_option 变化不影响版本。
     */
    private Integer version;

    /** 状态：0 启用 / 1 停用 */
    private String status;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
