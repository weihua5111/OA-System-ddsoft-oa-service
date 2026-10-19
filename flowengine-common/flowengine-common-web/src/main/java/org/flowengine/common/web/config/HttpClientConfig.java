package org.flowengine.common.web.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestTemplate;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * 通用 Web 配置
 * <p>提供 HttpClient、PasswordEncoder、RestTemplate 三个全局 Bean。
 * <p>
 * ⚠️ 20261019：原注释写「提供 HttpClient、PasswordEncoder、**RedisTemplate** 等全局 Bean」，
 * 但本类的 {@code redisTemplate} 定义**已被删除**（它一直被 RedisConfig 的同名 Bean 静默覆盖，
 * 从未真正生效）。详见本类末尾的说明。**RedisTemplate 归 {@code flowengine-common-redis} 的
 * {@code RedisConfig} 独家所有**，本包不再定义。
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

    // 20261019-删除本类原有的 redisTemplate(@Bean) 定义。
    //
    // 【为什么它是死代码】本类只有 @Configuration（不是 @AutoConfiguration），但落在
    // DromaraApplication 的 scanBasePackages="org.flowengine" 内，会被**组件扫描**当作
    // 用户配置先行注册；而 RedisConfig 是 AutoConfigurationImportSelector（DeferredImportSelector）
    // 里的自动配置，**最后**才处理。项目 spring.main.allow-bean-definition-overriding: true
    // ⇒ 同名 bean 由**后注册者覆盖**，所以最终生效的始终是 RedisConfig#redisTemplate
    // （value 序列化 = RedisSerializer.json()），本类这份（StringRedisSerializer）从未被使用。
    //
    // 【运行时证据，不是推断】BiDashboardServiceImpl:49 直接
    //   redisTemplate.opsForValue().set(cacheKey, vo, ...)   // vo 是 BiDashboardVo
    // 且 :39 用 (BiDashboardVo) 强转回读结果。StringRedisSerializer.serialize 会做 (String) o，
    // 传 POJO 会**当场** ClassCastException。全仓共 100 处注入、131 次 get、15 处强转成 POJO
    // （BiDashboardVo×7、T×5、ReliableMessage×4 等），应用长期正常运行 ⇒ 生效的必然是 JSON 那个。
    //
    // 【为什么必须删，而不是留着】它是一颗定时炸弹：只要有人调整 scanBasePackages、
    // 或去掉 allow-bean-definition-overriding、或改动自动配置顺序，String 版本就会胜出，
    // 上述 15 处 POJO 缓存读写会立刻 ClassCastException。留着=把启动/运行正确性押在配置顺序上。
    //
    // 【本类 javadoc 的订正】类注释原写「提供 HttpClient、PasswordEncoder、RedisTemplate 等全局 Bean」，
    // 已同步改为只列实际存在的三个 Bean。全仓无任何 @Qualifier("redisTemplate") 按名引用，
    // 且本方法依赖的 @Qualifier("redissonConnectionFactory") 由 RedisConfig:55 提供，删除不产生缺失依赖。
}
