package org.flowengine.admin.application.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.deser.std.NumberDeserializers;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 应用分类保存DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "应用分类保存DTO")
public class AppClassifySaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID（更新时需要）")
    @JsonSerialize(using = ToStringSerializer.class)
    @JsonDeserialize(using = NumberDeserializers.LongDeserializer.class)
    private Long id;

    @Schema(description = "分类名称")
    @NotBlank(message = "分类名称不能为空")
    private String classifyName;

    @Schema(description = "分类编码（可不填，系统将自动生成）")
    private String classifyCode;

    @Schema(description = "分类类型")
    private String type;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "父级ID")
    private Long parentId;

    @Schema(description = "排序")
    private Integer sort = 0;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "背景色")
    private String backgroundColor;

    // 20261105-chenweihua：状态取值为 0-正常、1-停用（RuoYi 字典 sys_normal_disable），
    // 默认值原写 1，调用方不传 status 时会新建出「停用」的分类，故改为 0-正常。
    @Schema(description = "状态：0-正常，1-停用")
    private Integer status = 0;

    @Schema(description = "是否显示：0-隐藏，1-显示")
    private Integer showFlag = 1;

    /** 不设默认值：null 表示本次不改动开关，避免状态/排序等局部保存把已开启的分类误关掉 */
    @Schema(description = "是否在应用页面显示：0-不显示，1-显示；不传表示不修改")
    private String showInApps;

    @Schema(description = "备注")
    private String remark;
}
