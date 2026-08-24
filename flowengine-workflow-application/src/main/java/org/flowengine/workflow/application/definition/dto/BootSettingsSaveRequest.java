package org.flowengine.workflow.application.definition.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 引导配置保存请求 - 与j前端 trunk 100%对齐
 * 
 * 对应j前端 saveBootSettings 参数结构:
 * {
 *   flowId, bootCreateStatus, traditionCreateStatus,
 *   bootCreateValue, traditionCreateValue, css, tabCss,
 *   title, content, backgroundPicture,
 *   headSetting, tabSetting, rightSetting
 * }
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(name = "BootSettingsSaveRequest", description = "引导配置保存请求 - 与j前端100%对齐")
public class BootSettingsSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID", required = true)
    private String flowId;

    @Schema(description = "引导新建状态: 0-关闭, 1-开启")
    private String bootCreateStatus;

    @Schema(description = "传统新建状态: 0-关闭, 1-开启")
    private String traditionCreateStatus;

    @Schema(description = "引导新建文案")
    private String bootCreateValue;

    @Schema(description = "传统新建文案")
    private String traditionCreateValue;

    @Schema(description = "样式选择: 1/2/3")
    private String css;

    @Schema(description = "Tab样式: 1-横, 2-竖")
    private String tabCss;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "背景图片")
    private String backgroundPicture;

    @Schema(description = "头部设置(JSON字符串)")
    private String headSetting;

    @Schema(description = "Tab设置(JSON字符串)")
    private String tabSetting;

    @Schema(description = "右区设置(JSON字符串)")
    private String rightSetting;

    @Schema(description = "配置ID(更新时必填)")
    private String id;
}
