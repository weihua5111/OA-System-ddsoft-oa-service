package org.flowengine.common.web.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestTemplate;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * 通用 Web 配置
 * <p>提供 HttpClient、PasswordEncoder、RedisTemplate 等全局 Bean
 *
 * @author 陈伟华
 */
@Configuration
public class HttpClientConfig {

    /**
     * JDK 内置 HttpClient，全局复用
     * 默认超时 30 秒，支持 HTTP/2
     */
    @Bean
    public HttpClient httpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    /**
     * BCrypt 密码编码器
     * 用于 SysMenuVerifyService 等组件的密码验证
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * RestTemplate Bean，用于文件转换服务等需要 HTTP 调用的场景
     */
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    /**
     * 通用 Object RedisTemplate（用于 SysMenuVerifyService 等直接注入 RedisTemplate 的场景）
     * JSON 序列化由调用方自行处理
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        template.setValueSerializer(stringSerializer);
        template.setHashValueSerializer(stringSerializer);
        template.afterPropertiesSet();
        return template;
    }
}
