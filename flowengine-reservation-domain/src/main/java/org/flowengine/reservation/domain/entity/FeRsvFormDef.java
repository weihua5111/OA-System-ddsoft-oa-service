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
 * <p><b>一个服务一段表单可以有多个版本行并存</b>：改版即新增一行、version 递增，
 * 旧版本原样保留。表上没有 (service_id, form_type, version) 唯一约束正是为此。
 * 若改为原地覆盖，管理员改一次表单，历史上所有引用该版本的订单都会失去还原依据——
 * 表注释「订单保存完整内容快照，此表改版不影响存量单」说的正是这件事。
 *
 * <p><b>version 的作用</b>：订单记下下单那一刻的 version，
 * 查看历史订单时按「服务+类型+版本」取回当时的表单定义来渲染。
 * 订单自身快照的填报值与这里的表单结构配套，两者缺一都无法还原。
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
