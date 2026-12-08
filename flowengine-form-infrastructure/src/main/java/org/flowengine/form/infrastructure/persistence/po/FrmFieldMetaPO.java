package org.flowengine.form.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.flowengine.form.domain.model.formdata.FieldMeta;

import java.time.LocalDateTime;

/**
 * 记录物理表里每一列的来源（前端字段、组件类型、PG 类型）
 */
@Data
@TableName("fe_frm_field_meta")
public class FrmFieldMetaPO implements FieldMeta {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 物理表 id（关联 fe_frm_physical_table.id） */
    private Long tableId;

    /** 前端字段名（form schema rule[].field） */
    private String fieldName;

    /** 物理列名（f_xxx） */
    private String dbColumn;

    /** PG 数据类型：VARCHAR/TEXT/BIGINT/NUMERIC/DATE/TIMESTAMP/JSONB/SMALLINT */
    private String dbType;

    /** 长度（VARCHAR 时有效） */
    private Integer dbLength;

    /** 小数位（NUMERIC 时有效） */
    private Integer dbDecimal;

    /** 1=可空, 0=非空 */
    private Short nullable;

    /** 列注释（中文名） */
    private String dbComment;

    /** 默认值 */
    private String defaultValue;

    /** 排序（从 0 开始） */
    private Integer ordinal;

    /** 前端组件类型（input/select/radio/...） */
    @TableField("widget_type")
    private String widgetType;

    /**
     * 字段生命周期
     *
     * <p>ACTIVE=生效中；RETIRED=设计器已删该组件但物理列保留（历史数据仍在）；
     * DISABLED=人工停用，不参与展示与校验。</p>
     *
     * <p>这里存 String 而不是 {@code FieldLifecycle} 枚举，理由与
     * {@code PhysicalTableStatus.fromCode} 相同：DB 里出现未知值时，
     * MP 的默认 EnumTypeHandler 会抛异常，把「一条观测字段坏了」
     * 升级成「整个列表接口 500」。枚举在读侧显式反解，非法值降级为 ACTIVE。</p>
     *
     * <p>枚举定义见 {@code org.flowengine.form.domain.model.formdata.FieldLifecycle}。</p>
     */
    private String lifecycle;

    private LocalDateTime createdTime;
}
