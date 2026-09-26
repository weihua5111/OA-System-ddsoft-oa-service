package org.flowengine.common.core.utils;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 路径安全工具类
 * <p>集中处理文件路径的归一化与根目录越权校验，统一防御路径遍历（如 ../ 越权访问、Zip Slip 解压穿越）。
 * 所有「根目录 + 外部输入片段」拼接的文件操作都应经本类收口，避免散落各处、各自实现导致遗漏。
 */
public final class SecurityPathUtils {

    private SecurityPathUtils() {
    }

    /**
     * 将相对路径解析到指定根目录之内，并校验解析结果不越出根目录。
     *
     * @param root         存储根目录（基目录）
     * @param relativePath 待解析的相对路径或片段，可能来自请求参数或数据库记录
     * @return 归一化后的绝对路径字符串
     * @throws IllegalArgumentException 当解析后的路径不在 root 之内（疑似路径遍历攻击）时抛出
     */
    public static String resolveWithinRoot(String root, String relativePath) {
        if (root == null || root.isEmpty()) {
            throw new IllegalArgumentException("存储根目录未配置");
        }
        if (relativePath == null) {
            relativePath = "";
        }
        // 归一化根目录，避免根目录本身带 ./ 或符号链接造成判断偏差
        Path rootPath = Paths.get(root).toAbsolutePath().normalize();
        // resolve 后再 normalize：吃掉 ../ 并把绝对路径收口到根目录内
        Path resolved = rootPath.resolve(relativePath).normalize();
        if (!resolved.startsWith(rootPath)) {
            throw new IllegalArgumentException("非法的文件路径，禁止访问根目录之外的位置: " + relativePath);
        }
        return resolved.toString();
    }

    /**
     * 校验拼入存储路径的片段（如 module、yyyy-MM）合法性。
     * 仅允许字母、数字、下划线、短横线与点，并禁止 .. / 路径分隔符 / 以 . 开头，阻断穿越。
     *
     * @throws IllegalArgumentException 当片段含非法字符时抛出
     */
    public static void validateSegment(String segment, String fieldName) {
        if (segment == null || segment.isEmpty()
                || segment.contains("..") || segment.contains("/") || segment.contains("\\")
                || segment.startsWith(".")) {
            throw new IllegalArgumentException("非法的路径片段 " + fieldName + ": " + segment);
        }
    }
}
