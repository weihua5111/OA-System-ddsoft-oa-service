package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.Map;
import java.util.function.BiFunction;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;

/** 轻量能力实现：元数据固定，执行逻辑由同域配置类的 Bean 方法提供。 */
final class SimpleCapability implements WaCapabilityHandler {

    private final String code;
    private final String name;
    private final String description;
    private final String category;
    private final String sideEffect;
    private final String schema;
    private final BiFunction<CapabilityContext, Map<String, Object>, Map<String, Object>> executor;

    SimpleCapability(String code, String name, String description, String category, String sideEffect,
                     String schema, BiFunction<CapabilityContext, Map<String, Object>, Map<String, Object>> executor) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.category = category;
        this.sideEffect = sideEffect;
        this.schema = schema;
        this.executor = executor;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public String description() {
        return description;
    }

    @Override
    public String category() {
        return category;
    }

    @Override
    public String sideEffect() {
        return sideEffect;
    }

    @Override
    public String parametersSchema() {
        return schema;
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        return executor.apply(ctx, args);
    }
}