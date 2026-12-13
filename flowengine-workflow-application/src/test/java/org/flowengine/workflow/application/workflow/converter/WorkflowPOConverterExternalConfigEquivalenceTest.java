package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.vo.ExternalConfigVO;
import org.flowengine.workflow.domain.model.config.ExternalConfig;
import org.flowengine.workflow.infrastructure.workflow.persistence.ExternalConfigPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * WorkflowPOConverter.toExternalConfigVOFromDomain 与 PO 版映射等价锁定
 * （AD-002 第九批：ExternalUseService.getConfig 换域投影出参）。
 *
 * <p>逐字段对照 MapStruct 生成的 toExternalConfigVO(ExternalConfigPO)：
 * 6 个同名直传字段一致，id/secretKey/status/description/delFlag 两侧同为 null
 * （PO 版被 @Mapping(ignore=true)），null 入参两侧同返回 null。
 */
@DisplayName("ExternalConfigVO 域映射与 PO 版等价（第九批）")
@Tag("dev")
class WorkflowPOConverterExternalConfigEquivalenceTest {

    private static ExternalConfigPO fullPo() {
        ExternalConfigPO po = new ExternalConfigPO();
        po.setConfigId("cfg-1");
        po.setExternalSystem("sysA");
        po.setApiKey("ak");
        po.setSecretKey("sk");
        po.setCallbackUrl("http://cb");
        po.setAuthType("api_key");
        po.setAllowedProcIds("[\"p1\"]");
        po.setEnabled(1);
        po.setStatus(2);
        po.setDescription("d");
        po.setDelFlag(1);
        po.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        po.setUpdateTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        po.setCreateBy("u1");
        po.setUpdateBy("u2");
        return po;
    }

    private static ExternalConfig fullDomain() {
        return ExternalConfig.builder()
                .configId("cfg-1").externalSystem("sysA").apiKey("ak").secretKey("sk")
                .callbackUrl("http://cb").authType("api_key").allowedProcIds("[\"p1\"]")
                .enabled(1).status(2).description("d").delFlag(1)
                .createTime(LocalDateTime.of(2026, 1, 1, 0, 0))
                .updateTime(LocalDateTime.of(2026, 2, 1, 0, 0))
                .createBy("u1").updateBy("u2")
                .build();
    }

    private static void assertVoEquals(ExternalConfigVO expected, ExternalConfigVO actual) {
        assertThat(actual.getId()).isEqualTo(expected.getId());
        assertThat(actual.getConfigId()).isEqualTo(expected.getConfigId());
        assertThat(actual.getExternalSystem()).isEqualTo(expected.getExternalSystem());
        assertThat(actual.getApiKey()).isEqualTo(expected.getApiKey());
        assertThat(actual.getSecretKey()).isEqualTo(expected.getSecretKey());
        assertThat(actual.getCallbackUrl()).isEqualTo(expected.getCallbackUrl());
        assertThat(actual.getStatus()).isEqualTo(expected.getStatus());
        assertThat(actual.getDescription()).isEqualTo(expected.getDescription());
        assertThat(actual.getCreateTime()).isEqualTo(expected.getCreateTime());
        assertThat(actual.getUpdateTime()).isEqualTo(expected.getUpdateTime());
        assertThat(actual.getDelFlag()).isEqualTo(expected.getDelFlag());
    }

    @Test
    @DisplayName("全字段输入：域版与 PO 版 VO 逐字段一致（ignore 字段两侧同 null）")
    void 全字段映射等价() {
        ExternalConfigVO poVo = WorkflowPoBaselineConverter.INSTANCE.toExternalConfigVO(fullPo());
        ExternalConfigVO domainVo = WorkflowPOConverter.INSTANCE.toExternalConfigVOFromDomain(fullDomain());
        assertVoEquals(poVo, domainVo);
        // ignore 清单显式钉死：两侧都不得映射这些字段
        assertThat(domainVo.getId()).isNull();
        assertThat(domainVo.getSecretKey()).isNull();
        assertThat(domainVo.getStatus()).isNull();
        assertThat(domainVo.getDescription()).isNull();
        assertThat(domainVo.getDelFlag()).isNull();
    }

    @Test
    @DisplayName("null 入参：两侧同返回 null；空对象两侧 VO 全 null")
    void null与空对象等价() {
        assertThat(WorkflowPOConverter.INSTANCE.toExternalConfigVOFromDomain(null)).isNull();
        assertThat(WorkflowPoBaselineConverter.INSTANCE.toExternalConfigVO(null)).isNull();
        assertVoEquals(WorkflowPoBaselineConverter.INSTANCE.toExternalConfigVO(new ExternalConfigPO()),
                WorkflowPOConverter.INSTANCE.toExternalConfigVOFromDomain(new ExternalConfig()));
    }
}