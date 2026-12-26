package org.flowengine.system.integration;

import org.flowengine.common.core.exception.ServiceException;

import java.util.Locale;

/**
 * apiKeyRef 解析：只接受 {@code env://NAME} 与 {@code secret://NAME}，禁止明文。
 *
 * <p>解析失败一律抛出带稳定错误码 {@code MODEL_SECRET_RESOLVE_FAILED} 的
 * {@link ServiceException}，绝不返回空密钥继续发请求；错误信息不包含密钥取值。
 *
 * <p>{@code env://NAME} 严格读取环境变量；{@code secret://NAME} 读取
 * 系统属性 {@code model.gateway.secret.NAME} 或环境变量 {@code SECRET_<NAME>} /
 * {@code MODEL_GATEWAY_SECRET_<NAME>}（由部署侧注入的密钥占位来源提供）。
 */
public final class ModelGatewaySecretResolver {

    public static final String CODE_SECRET_RESOLVE_FAILED = "MODEL_SECRET_RESOLVE_FAILED";
    public static final String CODE_SECRET_REF_ONLY = "MODEL_SECRET_REF_ONLY";
    public static final String SECRET_PROPERTY_PREFIX = "model.gateway.secret.";

    private ModelGatewaySecretResolver() {
    }

    public static String resolve(String apiKeyRef) {
        if (apiKeyRef == null || apiKeyRef.isBlank()) {
            throw new ServiceException("[" + CODE_SECRET_RESOLVE_FAILED
                    + "] apiKeyRef 未配置（仅支持 env:// 或 secret:// 引用）");
        }
        String ref = apiKeyRef.trim();
        if (ref.startsWith("env://")) {
            String name = ref.substring("env://".length()).trim();
            if (name.isEmpty()) {
                throw new ServiceException("[" + CODE_SECRET_RESOLVE_FAILED + "] env:// 引用缺少环境变量名");
            }
            String value = System.getenv(name);
            if (value == null || value.isBlank()) {
                throw new ServiceException("[" + CODE_SECRET_RESOLVE_FAILED
                        + "] 环境变量未配置或为空: " + name + "（env:// 引用）");
            }
            return value.trim();
        }
        if (ref.startsWith("secret://")) {
            String name = ref.substring("secret://".length()).trim();
            if (name.isEmpty()) {
                throw new ServiceException("[" + CODE_SECRET_RESOLVE_FAILED + "] secret:// 引用缺少密钥名称");
            }
            String value = lookupSecret(name);
            if (value == null || value.isBlank()) {
                throw new ServiceException("[" + CODE_SECRET_RESOLVE_FAILED
                        + "] 密钥引用无法解析: secret://" + name
                        + "（请配置系统属性 " + SECRET_PROPERTY_PREFIX + name
                        + " 或环境变量 SECRET_" + normalize(name) + "）");
            }
            return value.trim();
        }
        throw new ServiceException("[" + CODE_SECRET_REF_ONLY + "] apiKeyRef 只能使用 secret:// 或 env:// 引用，禁止明文密钥");
    }

    private static String lookupSecret(String name) {
        String property = System.getProperty(SECRET_PROPERTY_PREFIX + name);
        if (property != null && !property.isBlank()) {
            return property;
        }
        String normalized = normalize(name);
        String value = System.getenv("SECRET_" + normalized);
        if (value != null && !value.isBlank()) {
            return value;
        }
        return System.getenv("MODEL_GATEWAY_SECRET_" + normalized);
    }

    private static String normalize(String name) {
        return name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
    }
}
