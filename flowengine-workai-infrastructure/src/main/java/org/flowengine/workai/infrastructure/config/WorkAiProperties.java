package org.flowengine.workai.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * WorkAi 对话配置（只保留「供应商目录」这一层，其余调优参数由使用方按需读 key）。
 *
 * <p><b>为什么全部走 {@code ${ENV:默认值}} 而不是把 Key 写进仓库</b>：
 * 开发期用开发者本机环境变量注入自己的测试 Key，生产由部署方 admin 在后台配置；
 * 仓库里的 yml 只保留空默认值占位，任何一次 clone 都拿不到可用的凭证。
 *
 * <p>默认值一律保留（即使为空）—— 删掉默认值会让未配置环境变量的部署方直接启动失败，
 * 这个项目既有约定是「配置项可缺省、功能按需开启」，见 .workai/memory/MEMORY.md 配置写法铁律。
 *
 * <p><b>为什么这里没有 system-prompt / 并发 / 超时这些字段</b>：它们的使用者是
 * 应用层与接口层，各自用 {@code @Value} 读同一个 key（应用层不能依赖基础设施类型，R4）。
 * 配置类再声明一遍就成了第二份真值来源，改一处忘一处只会更难查，所以只留目录必需的字段。
 */
@Data
@ConfigurationProperties(prefix = "flowengine.workai")
public class WorkAiProperties {

    /** 总开关；关掉后 /workai/models 返回空列表、对话接口直接报「未配置」 */
    private boolean enabled = true;

    /** 供应商连接配置 */
    private Provider provider = new Provider();

    /** 一个 OpenAI 兼容端点 + 一组模型名 */
    @Data
    public static class Provider {

        /** 供应商键，前端与日志里用它定位连接（不参与上游协议） */
        private String key = "default";

        /** 界面上展示的供应商名称 */
        private String displayName = "默认模型";

        /** 仅支持 OPENAI_COMPATIBLE；保留字段是为了后续接 Anthropic 等原生协议 */
        private String type = "OPENAI_COMPATIBLE";

        /** 形如 https://host/compatible-mode/v1，代码会自行拼 /chat/completions */
        private String baseUrl = "";

        /** 凭证；只在环境变量里出现，为空即视为未配置 */
        private String apiKey = "";

        /** 默认模型名，例如 qwen3.8-flash */
        private String modelKey = "";

        /** 默认模型在界面上的展示名，留空时用 modelKey */
        private String modelLabel = "";

        /** 同一端点下额外可选的模型名，逗号分隔；留空表示只提供 modelKey 一个 */
        private String extraModels = "";

        /** 单次请求上游超时 */
        private int timeoutSeconds = 120;

        /** 单次输出上限 */
        private int maxOutputTokens = 4096;
    }
}
