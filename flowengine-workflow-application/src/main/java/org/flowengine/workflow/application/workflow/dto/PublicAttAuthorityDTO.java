package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Tab1: 基本属性 - 公共附件权限 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "公共附件权限配置")
public class PublicAttAuthorityDTO {
    private UserCrossAuthorityDTO userCrossAuthority;
    private CcUserAuthorityDTO ccUser;
    private TempSignUserDTO[] tempSignUser;
    private OtherStepAttDTO[] otherStep;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttFunDTO {
        private Boolean edit;
        private Boolean read;
        private Boolean download;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserCrossAuthorityDTO {
        private Boolean value;
        private AttFunDTO attFun;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CcUserAuthorityDTO {
        private Boolean value;
        private AttFunDTO attFun;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TempSignUserDTO {
        private String type;
        private Boolean value;
        private AttFunDTO attFun;
    }

    /**
     * 其它步骤权限：对哪些其它步骤开放附件权限，以及具体权限位。
     *
     * <p>字段含义：
     * <ul>
     *   <li>{@code stepIds} - 受此权限配置的其它步骤 id 列表（可多选）</li>
     *   <li>{@code value}   - 启用标志：勾上后整条记录生效，不勾则忽略（前端 UI 名为"启用"）</li>
     *   <li>{@code attFun}  - 具体附件权限：edit(在线编辑) / read(仅阅读) / download(仅下载)</li>
     * </ul>
     *
     * <p>改造说明：原字段是单值 {@code stepId: String} + {@code status: 'do'|'done'},
     * 与本 DTO 其他三块（{@link UserCrossAuthorityDTO} / {@link CcUserAuthorityDTO}
     * / {@link TempSignUserDTO}）的"启用标志 + 三个权限位"风格不一致，
     * 且无法让多个其它步骤共用一条权限。改为现结构后风格统一，含义更清晰。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OtherStepAttDTO {
        private List<String> stepIds;
        private Boolean value;
        private AttFunDTO attFun;
    }
}
