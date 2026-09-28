package org.flowengine.workflow.infrastructure.oss;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import org.flowengine.common.core.utils.SecurityPathUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 本地文件存储实现
 *
 * @author ChenWeihua
 */
@Service
public class LocalOssUploadServiceImpl implements IOssUploadService {

    private static final Logger log = LoggerFactory.getLogger(LocalOssUploadServiceImpl.class);

    @Value("${flowengine.oss.local.root:/data/oss}")
    private String localRoot;

    @Value("${flowengine.oss.base-url:http://localhost:8080/files}")
    private String baseUrl;

    /**
     * 延迟注入自身代理，解决同类方法调用不走AOP代理问题
     */
    @Lazy
    @Resource
    private IOssUploadService self;

    @Override
    public String upload(byte[] data, String path) {
        return self.upload(data, path, null);
    }

    @Override
    public String upload(byte[] data, String path, String fileName) {
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("文件数据不能为空");
        }

        String fullPath = SecurityPathUtils.resolveWithinRoot(localRoot, stripLeadingSlash(path));

        try {
            // 确保目录存在
            Path dirPath = Paths.get(fullPath).getParent();
            if (dirPath != null && !Files.exists(dirPath)) {
                Files.createDirectories(dirPath);
            }

            // 写入文件
            Path filePath = Paths.get(fullPath);
            Files.write(filePath, data);
            
            log.info("文件上传成功: {}", fullPath);
            
            return getUploadPath(path);
        } catch (IOException e) {
            log.error("文件上传失败: path={}", fullPath, e);
            throw new RuntimeException("文件上传失败: " + e.getMessage());
        }
    }

    @Override
    public String getUploadPath(String path) {
        if (StringUtils.isEmpty(path)) {
            return null;
        }
        
        // 移除开头的斜杠
        String cleanPath = path.startsWith("/") ? path.substring(1) : path;
        return baseUrl + "/" + cleanPath;
    }

    @Override
    public boolean delete(String path) {
        if (StringUtils.isEmpty(path)) {
            return false;
        }

        try {
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：归一化根内校验，阻断 ../ 越权删除
            String fullPath = SecurityPathUtils.resolveWithinRoot(localRoot, stripLeadingSlash(path));
            Path filePath = Paths.get(fullPath);
            
            if (Files.exists(filePath)) {
                Files.delete(filePath);
                log.info("文件删除成功: {}", fullPath);
                return true;
            }
            
            log.warn("文件不存在: {}", fullPath);
            return false;
        } catch (IOException e) {
            log.error("文件删除失败: path={}", path, e);
            return false;
        }
    }

    @Override
    public boolean exists(String path) {
        if (StringUtils.isEmpty(path)) {
            return false;
        }

        try {
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：归一化根内校验，阻断 ../ 越权探测
            String fullPath = SecurityPathUtils.resolveWithinRoot(localRoot, stripLeadingSlash(path));
            return Files.exists(Paths.get(fullPath));
        } catch (Exception e) {
            log.error("检查文件是否存在失败: path={}", path, e);
            return false;
        }
    }

    /**
     * 兼容业务侧可能以 / 开头的路径写法：去除单个前导斜杠后再做根内归一化，
     * 避免 resolve 将带根前缀的相对路径误判为绝对路径。
     */
    private String stripLeadingSlash(String path) {
        return path.startsWith("/") ? path.substring(1) : path;
    }
}
