package org.flowengine.superform.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 超级表单实例操作日志实体
 * <p>
 * 新增操作日志——记录主表表单字段与各业务页签数据的
 * 新建/编辑/删除，以及实例的访问与分享。
 * 表结构见 script/ddl/postgresql/migrations/V20261108_03__super_form_collab_extend.sql。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance_log")
public class SuperFormInstanceLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 超级表单实例ID */
    private Long instanceId;

    /** 操作类型（create/update/delete/view/share） */
    private String action;

    /** 操作对象类型（main=主表表单 record=业务记录 table=超级表格行 instance=实例） */
    private String targetType;

    /** 操作对象ID（可空） */
    private String targetId;

    /** 操作对象名称（可空） */
    private String targetName;

    /** 补充说明（JSON 文本或文本描述） */
    private String detail;

    /** 操作人用户ID */
    private String operatorId;

    /** 操作人姓名 */
    private String operatorName;

    /** 操作时间 */
    private LocalDateTime createTime;

    /**
     * 创建缺省：操作对象类型为空时回落 instance。
     * 操作人 ID/姓名依赖登录上下文，由应用层解析后传入。
     */
    public SuperFormInstanceLog initForCreate(Long instanceId, String action, String targetType,
                                              String targetId, String targetName, String detail,
                                              String operatorId, String operatorName) {
        return setInstanceId(instanceId)
                .setAction(action)
                .setTargetType(targetType == null ? "instance" : targetType)
                .setTargetId(targetId)
                .setTargetName(targetName)
                .setDetail(detail)
                .setOperatorId(operatorId)
                .setOperatorName(operatorName)
                .setCreateTime(LocalDateTime.now());
    }

    /** 操作类型显示名（未知码原样返回，null 落「操作」） */
    public static String resolveActionName(String action) {
        if (action == null) {
            return "操作";
        }
        return switch (action) {
            case "create" -> "新建";
            case "update" -> "编辑";
            case "delete" -> "删除";
            case "view" -> "访问";
            case "share" -> "分享";
            // 通知投递失败也留一条痕，运维能查到"发了但没送到"
            case "share_notice_failed" -> "通知失败";
            default -> action;
        };
    }

    /** 操作对象类型显示名（未知码与 null 均落「实例」） */
    public static String resolveTargetTypeName(String targetType) {
        if (targetType == null) {
            return "实例";
        }
        return switch (targetType) {
            case "main" -> "主表表单";
            case "record" -> "业务记录";
            case "table" -> "表格数据";
            case "comment" -> "评论";
            default -> "实例";
        };
    }
}
