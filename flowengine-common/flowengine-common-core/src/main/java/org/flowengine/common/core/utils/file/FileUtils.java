package org.flowengine.common.core.utils.file;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.io.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 文件工具类
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class FileUtils {

    /**
     * 下载文件名重新编码
     */
    public static void setAttachmentResponseHeader(HttpServletResponse response, String filename) throws UnsupportedEncodingException {
        String encodedFilename = URLEncoder.encode(filename, StandardCharsets.UTF_8);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + encodedFilename);
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE + ";charset=UTF-8");
    }

    /**
     * 获取文件扩展名
     */
    public static String getExtension(String filename) {
        if (filename == null || filename.isEmpty()) {
            return "";
        }
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex < 0) {
            return "";
        }
        return filename.substring(lastDotIndex + 1);
    }

    /**
     * 获取不带扩展名的文件名
     */
    public static String getNameWithoutExtension(String filename) {
        if (filename == null || filename.isEmpty()) {
            return filename;
        }
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex < 0) {
            return filename;
        }
        return filename.substring(0, lastDotIndex);
    }

    /**
     * 判断文件是否存在
     */
    public static boolean exists(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        return Files.exists(Paths.get(path));
    }

    /**
     * 删除文件
     */
    public static boolean delete(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        try {
            Path filePath = Paths.get(path);
            return Files.deleteIfExists(filePath);
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 读取文件内容
     */
    public static String readToString(String path) {
        if (path == null || path.isEmpty()) {
            return "";
        }
        try {
            return Files.readString(Paths.get(path));
        } catch (IOException e) {
            return "";
        }
    }

    /**
     * 写入文件内容
     */
    public static boolean writeString(String path, String content) {
        if (path == null || path.isEmpty() || content == null) {
            return false;
        }
        try {
            Files.writeString(Paths.get(path), content);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 复制文件
     */
    public static boolean copy(String source, String target) {
        if (source == null || target == null) {
            return false;
        }
        try {
            Files.copy(Paths.get(source), Paths.get(target));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 移动文件
     */
    public static boolean move(String source, String target) {
        if (source == null || target == null) {
            return false;
        }
        try {
            Files.move(Paths.get(source), Paths.get(target));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 获取文件大小（字节）
     */
    public static long size(String path) {
        if (path == null || path.isEmpty()) {
            return 0;
        }
        try {
            return Files.size(Paths.get(path));
        } catch (IOException e) {
            return 0;
        }
    }

    /**
     * 创建目录
     */
    public static boolean mkdirs(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        try {
            Files.createDirectories(Paths.get(path));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 判断是否为目录
     */
    public static boolean isDirectory(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        return Files.isDirectory(Paths.get(path));
    }

    /**
     * 判断是否为文件
     */
    public static boolean isFile(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        return Files.isRegularFile(Paths.get(path));
    }

    /**
     * 删除文件
     */
    public static boolean del(Path path) {
        if (path == null) {
            return false;
        }
        try {
            return Files.deleteIfExists(path);
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 创建临时文件
     */
    public static File createTempFile() {
        try {
            return File.createTempFile("upload_", ".tmp");
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * 获取MIME类型
     */
    public static String getMimeType(String fileName) {
        if (fileName == null) {
            return null;
        }
        try {
            return Files.probeContentType(Paths.get(fileName));
        } catch (IOException e) {
            return "application/octet-stream";
        }
    }
}
