package org.flowengine.teable.config;

import io.netty.channel.ChannelOption;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;

/**
 * Teable WebClient 装配（照 flowengine-adapter 的 HTTP 客户端范式）。
 *
 * 20261113-chenweihua：Authorization 头在客户端统一注入（Bearer API token），
 * 转发路径不带任何凭据参数；超时与内存上限显式设定，防大响应打爆堆。
 */
@Configuration
@RequiredArgsConstructor
public class TeableClientConfiguration {

    private final TeableProperties properties;

    @Bean
    public WebClient teableWebClient() {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, properties.getTimeoutSeconds() * 1000)
                .responseTimeout(Duration.ofSeconds(properties.getTimeoutSeconds()));
        return WebClient.builder()
                .baseUrl(properties.getApiUrl())
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                // 16MB：record 批量写入/导出可能较大，超出即报错而非 OOM
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                .build();
    }
}