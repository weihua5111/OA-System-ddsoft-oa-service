package org.flowengine.pm.application.support;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.config.PmConfigModel;

/**
 * 项目配置 JSON 解析（20261127-chenweihua）
 * <p>
 * config_json 是整块读写的 text 列；解析开启 FAIL_ON_TRAILING_TOKENS，
 * "{}{}" 这类尾随垃圾必须报错而不是落库后加载时炸。
 */
public final class PmConfigs {

    private static final ObjectMapper MAPPER = JsonMapper.builder().addModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private PmConfigs() {
    }

    public static PmConfigModel parse(String json) {
        if (json == null || json.isBlank()) {
            throw new ServiceException("项目配置为空");
        }
        try {
            PmConfigModel model = MAPPER.readValue(json, PmConfigModel.class);
            if (model.getWorkflow() == null || model.getRoles() == null) {
                throw new ServiceException("项目配置缺少工作流或角色方案");
            }
            return model;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("项目配置不是合法 JSON：" + e.getMessage());
        }
    }

    public static String toJson(PmConfigModel model) {
        try {
            return MAPPER.writeValueAsString(model);
        } catch (Exception e) {
            throw new ServiceException("项目配置序列化失败");
        }
    }
}