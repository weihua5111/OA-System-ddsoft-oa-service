package org.flowengine.common.web.core;

import cn.hutool.captcha.generator.CodeGenerator;
import cn.hutool.captcha.generator.MathGenerator;
import cn.hutool.captcha.generator.RandomGenerator;

import java.security.SecureRandom;

/**
 * 验证码随机源（密码学安全）
 *
 * <p>20261019-安全整改（L-7 同类问题的遗漏项）：验证码属于凭据，必须用密码学安全的随机源。
 * 项目内 {@code OaMenuAppService} 的短信验证码已按该口径换成 {@link SecureRandom}，
 * 但图形验证码与邮箱验证码仍在用 Hutool 的生成器，而 Hutool 的
 * {@code RandomUtil.getRandom()} 返回的是 {@link java.util.concurrent.ThreadLocalRandom}
 * （不是 {@link SecureRandom}），{@code RandomGenerator} / {@code MathGenerator} 内部都走它。</p>
 *
 * <p><b>结论是实测出来的，不是反编译猜的</b>：反编译 hutool-all 5.8.43 可见
 * {@code RandomUtil.getRandom()} 返回 {@code ThreadLocalRandom}，
 * {@code RandomGenerator#generate()} 调用 {@code RandomUtil.randomString}，
 * {@code MathGenerator#generate()} 调用 {@code RandomUtil.randomChar/randomInt}；
 * 再用最小复现程序采样 20000 次确认输出形状，两者必须完全一致：</p>
 * <ul>
 *   <li>{@code RandomGenerator(n)}：长度恒为 {@code n}，字符集恒为 62 个（{@code 0-9 A-Z a-z}）；</li>
 *   <li>{@code MathGenerator(n, false)}：长度恒为 {@code 2n+2}，形如 {@code "8-1="}，
 *       数字取 {@code 0-9}，运算符取 {@code + - *}，末位恒为 {@code =}。
 *       调用方会去掉 {@code =} 后交给 SpEL 求值（见 CaptchaController#getCodeImpl），
 *       所以这里必须原样保留结尾的 {@code =}。</li>
 * </ul>
 *
 * <p><b>实现方式</b>：不重新实现整个生成器，而是<b>继承 Hutool 的生成器、只覆写 {@code generate()}</b>
 * 换掉随机源。这样 {@code verify()} 的比对语义、长度字段等全部沿用原实现，
 * 前端渲染与后端比对逻辑一行都不用改。</p>
 *
 * @author 陈伟华
 */
public final class SecureCaptchaGenerator {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /** 与 Hutool {@code RandomGenerator} 默认字符集完全一致（实测 62 个字符）。 */
    private static final char[] BASE_CHAR_NUMBER =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz".toCharArray();

    /** 与 Hutool {@code MathGenerator} 的运算符集合一致。 */
    private static final char[] MATH_OPERATORS = {'+', '-', '*'};

    private SecureCaptchaGenerator() {
    }

    /**
     * 生成纯数字验证码（邮箱验证码使用）。
     *
     * @param length 位数
     * @return 定长数字串
     */
    public static String randomNumbers(int length) {
        return randomDigits(Math.max(1, length));
    }

    /**
     * 字符验证码生成器：形状与 {@code verify()} 语义完全沿用 Hutool {@code RandomGenerator}，
     * 只把随机源换成 {@link SecureRandom}。
     *
     * @param length 字符数
     * @return {@link CodeGenerator}
     */
    public static CodeGenerator charGenerator(int length) {
        final int n = Math.max(1, length);
        return new RandomGenerator(n) {
            @Override
            public String generate() {
                StringBuilder sb = new StringBuilder(n);
                for (int i = 0; i < n; i++) {
                    sb.append(BASE_CHAR_NUMBER[SECURE_RANDOM.nextInt(BASE_CHAR_NUMBER.length)]);
                }
                return sb.toString();
            }
        };
    }

    /**
     * 算式验证码生成器：形状对齐 {@code MathGenerator(n, false)}，输出 {@code "8-1="}，
     * 末尾的 {@code =} 必须保留（调用方去掉它之后才交给 SpEL 求值）。
     *
     * @param numberLength 操作数位数
     * @return {@link CodeGenerator}
     */
    public static CodeGenerator mathGenerator(int numberLength) {
        final int n = Math.max(1, numberLength);
        return new MathGenerator(n, false) {
            @Override
            public String generate() {
                return randomDigits(n)
                        + MATH_OPERATORS[SECURE_RANDOM.nextInt(MATH_OPERATORS.length)]
                        + randomDigits(n)
                        + "=";
            }
        };
    }

    private static String randomDigits(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append((char) ('0' + SECURE_RANDOM.nextInt(10)));
        }
        return sb.toString();
    }
}
